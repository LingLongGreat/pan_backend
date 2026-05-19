# 分片上传 Bug 修复文档

## 问题概述

**错误日志**：
```
ERROR 50188 --- [nio-8080-exec-5] com.pan.common.GlobalExceptionHandler : 业务异常: 分片不完整，无法合并
```

**现象**：分片上传完成后，调用合并接口时提示"分片不完整"，导致上传失败。

---

## 什么是竞态条件（Race Condition）

**定义**：两个或多个操作同时执行，结果取决于操作执行的时序。

### 生活类比：银行转账

账户余额 1000 元，同时发生两笔转账：+500 元 和 -300 元

| 时序 | 转账A读余额 | 转账B读余额 | 转账A写余额 | 转账B写余额 | 最终余额 |
|------|------------|------------|------------|------------|---------|
| 正常 | 1000 | — | 1500 | — | 1200 ✅ |
| 并发 | 1000 | 1000 | 1500 | 700 | **700** ❌ |

B 的操作丢失了 500 元。

### 代码中的竞态

```
Thread 1                    Thread 2
────────                    ────────
read: chunks = ""          
                           read: chunks = ""
write: chunks = "0"         
                           write: chunks = "1"  // 覆盖了 Thread 1！
```

**问题**：两个线程同时读取，都以为自己是唯一在修改，结果一个修改被另一个覆盖。

### 修复方法对比

| 方法 | 原理 | 适用场景 |
|------|------|---------|
| **悲观锁** | 先加锁，其他线程等待 | 高并发写入 |
| **乐观锁 + 版本号** | 写入时检查版本，冲突重试 | 低并发 |
| **原子操作** | 数据库原生支持 | 简单计数/累加 |

**悲观锁工作原理**：SELECT 时加 `FOR UPDATE`，数据库保证同一时刻只有一个事务能操作该行。

---

## Bug 1: 并发竞态条件导致分片丢失

### 问题原因

`uploadChunk` 方法存在经典的 **读-改-写（Read-Modify-Write）竞态问题**。

**问题代码位置**：`FileServiceImpl.java` 第 219-226 行

```java
// 4. 更新已上传的分片列表
Set<Integer> uploadedChunks = new HashSet<>(parseUploadedChunks(task.getUploadedChunks()));
uploadedChunks.add(chunkIndex);
task.setUploadedChunks(uploadedChunks.stream()
        .sorted()
        .map(String::valueOf)
        .collect(Collectors.joining(",")));
uploadTaskRepository.save(task);
```

### 复现场景

当**前端并发上传多个分片**时，不同分片的请求会同时执行上述代码：

| 时间线 | 分片0线程 | 分片1线程 | 数据库 uploadedChunks |
|--------|----------|----------|---------------------|
| T1 | 读取 `""` | | `""` |
| T2 | | 读取 `""` | `""` |
| T3 | 写入 `"0"` | | `"0"` |
| T4 | | **覆盖写入 `"1"`** | `"1"` ❌ |

**结果**：分片 0 被分片 1 覆盖丢失，数据库只记录了最后一个到达的分片。

### 触发条件

1. 前端使用并发方式上传分片（同时发送多个分片请求）
2. 文件分片数量 >= 2
3. 网络延迟较低时更容易触发（延迟高时请求会错开）

### 修复方案

使用 **悲观锁**（Pessimistic Lock）确保同一时刻只有一个分片请求能操作同一条记录。

**Repository 新增方法**：
```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT t FROM UploadTask t WHERE t.uploadId = :uploadId AND t.userId = :userId")
Optional<UploadTask> findByUploadIdAndUserIdWithLock(
        @Param("uploadId") String uploadId, 
        @Param("userId") Long userId);
```

**Service 调用变更**：
```java
// 修复前
UploadTask task = uploadTaskRepository.findByUploadIdAndUserId(uploadId, userId)

// 修复后（使用悲观锁）
UploadTask task = uploadTaskRepository.findByUploadIdAndUserIdWithLock(uploadId, userId)
```

**工作原理**：数据库会对该行加排他锁，其他并发请求会等待锁释放后依次执行，确保分片记录不会被覆盖。

---

## Bug 2: 断点续传失效

### 问题原因

`initChunkUpload` 方法每次调用都生成**新的 UUID** 作为 uploadId，然后拿这个新 UUID 去数据库查询是否有已有任务。

**问题代码位置**：`FileServiceImpl.java` 第 151-168 行

```java
// 2. 生成上传ID（每次都生成新的）
String uploadId = UUID.randomUUID().toString().replace("-", "");

// 3. 检查是否已存在相同的上传任务（用新UUID去查，永远找不到！）
Optional<UploadTask> existingTask = uploadTaskRepository
        .findByUploadIdAndUserId(uploadId, userId);  // ← 永远为空
```

### 复现场景

1. 用户选择一个大文件开始上传
2. 前端调用 `initChunkUpload` 创建任务（生成 uploadId_1）
3. 网络波动，前端再次调用 `initChunkUpload` 重试
4. 系统生成新 uploadId_2，查询 uploadId_2 → **找不到**
5. 系统创建**新任务**（uploadId_2），之前的 uploadId_1 及其已上传的分片全部作废

### 触发条件

1. 前端因网络问题重试 `initChunkUpload` 接口
2. 用户刷新页面后重新选择同一文件上传
3. 任何导致 `initChunkUpload` 被多次调用的场景

### 修复方案

改用 **文件 MD5 + 用户ID + 状态** 组合查询，支持同一文件的断点续传。

**Repository 新增方法**：
```java
@Query("SELECT t FROM UploadTask t WHERE t.fileMd5 = :fileMd5 AND t.userId = :userId AND t.status = :status")
Optional<UploadTask> findByFileMd5AndUserIdAndStatus(
        @Param("fileMd5") String fileMd5, 
        @Param("userId") Long userId, 
        @Param("status") Integer status);
```

**Service 调用变更**：
```java
// 修复前：永远找不到
Optional<UploadTask> existingTask = uploadTaskRepository
        .findByUploadIdAndUserId(uploadId, userId);

// 修复后：根据文件MD5查重
Optional<UploadTask> existingTask = uploadTaskRepository
        .findByFileMd5AndUserIdAndStatus(request.getFileMd5(), userId, 0);
```

**返回结果变更**：
```java
if (existingTask.isPresent()) {
    UploadTask task = existingTask.get();
    // 复用已有任务的 uploadId，返回已上传的分片列表
    return InitUploadResponse.builder()
            .uploadId(task.getUploadId())  // 返回原 uploadId
            .uploadedChunks(parseUploadedChunks(task.getUploadedChunks()))
            .build();
}
```

---

## 文件修改清单

| 文件 | 修改内容 |
|------|---------|
| `UploadTaskRepository.java` | 新增 `findByUploadIdAndUserIdWithLock` 方法（悲观锁）<br>新增 `findByFileMd5AndUserIdAndStatus` 方法（断点续传） |
| `FileServiceImpl.java` | `initChunkUpload`：改用 fileMd5 查重，支持断点续传<br>`uploadChunk`：改用悲观锁查询，解决并发丢失 |

---

## 修复后效果

1. **并发上传安全**：多个分片同时上传时，不会出现分片丢失
2. **断点续传可用**：同一文件重复初始化时，返回已有任务和已上传分片
3. **日志增强**：增加关键步骤的日志输出，便于排查问题

---

## 相关代码文件

- `src/main/java/com/pan/service/impl/FileServiceImpl.java`
- `src/main/java/com/pan/repository/UploadTaskRepository.java`
- `src/main/java/com/pan/entity/UploadTask.java`
