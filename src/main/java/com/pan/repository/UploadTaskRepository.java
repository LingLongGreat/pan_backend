package com.pan.repository;

import com.pan.entity.UploadTask;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 上传任务数据访问层
 */
@Repository
public interface UploadTaskRepository extends JpaRepository<UploadTask, String> {
    
    /**
     * 根据上传ID和用户ID查询任务
     */
    Optional<UploadTask> findByUploadIdAndUserId(String uploadId, Long userId);
    
    /**
     * 根据上传ID和用户ID查询任务（带悲观锁，用于并发场景下的安全更新）
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM UploadTask t WHERE t.uploadId = :uploadId AND t.userId = :userId")
    Optional<UploadTask> findByUploadIdAndUserIdWithLock(@Param("uploadId") String uploadId, @Param("userId") Long userId);
    
    /**
     * 根据文件MD5、用户ID和状态查询进行中的上传任务（用于断点续传）
     */
    @Query("SELECT t FROM UploadTask t WHERE t.fileMd5 = :fileMd5 AND t.userId = :userId AND t.status = :status")
    Optional<UploadTask> findByFileMd5AndUserIdAndStatus(
            @Param("fileMd5") String fileMd5, 
            @Param("userId") Long userId, 
            @Param("status") Integer status);
    
    /**
     * 查询用户的所有进行中的上传任务
     */
    List<UploadTask> findByUserIdAndStatus(Long userId, Integer status);
    
    /**
     * 删除用户的所有进行中的上传任务
     */
    @Modifying
    @Query("DELETE FROM UploadTask u WHERE u.userId = :userId AND u.status = :status")
    void deleteByUserIdAndStatus(@Param("userId") Long userId, @Param("status") Integer status);
    
    /**
     * 清理过期任务（超过24小时未完成）
     */
    @Modifying
    @Query("DELETE FROM UploadTask u WHERE u.createTime < :expireTime AND u.status = 0")
    void deleteExpiredTasks(@Param("expireTime") LocalDateTime expireTime);
}
