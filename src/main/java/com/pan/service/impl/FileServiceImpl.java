package com.pan.service.impl;

import com.pan.common.BusinessException;
import com.pan.common.Constants;
import com.pan.common.ErrorCode;
import com.pan.dto.request.*;
import com.pan.dto.response.FileDetailResponse;
import com.pan.dto.response.FileListResponse;
import com.pan.dto.response.InitUploadResponse;
import com.pan.entity.File;
import com.pan.entity.Folder;
import com.pan.entity.RecycleBin;
import com.pan.entity.UploadTask;
import com.pan.entity.User;
import com.pan.repository.FileRepository;
import com.pan.repository.FolderRepository;
import com.pan.repository.RecycleBinRepository;
import com.pan.repository.UploadTaskRepository;
import com.pan.repository.UserRepository;
import com.pan.service.FileService;
import cn.hutool.core.io.FileUtil;
import jakarta.persistence.LockModeType;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 文件服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {
    
    private final FileRepository fileRepository;
    private final FolderRepository folderRepository;
    private final UserRepository userRepository;
    private final RecycleBinRepository recycleBinRepository;
    private final UploadTaskRepository uploadTaskRepository;
    
    @Value("${pan.storage.local-path:D:/uploads}")
    private String localPath;
    
    @Value("${pan.storage.max-file-size:1073741824}")
    private Long maxFileSize;
    
    @Value("${pan.storage.default-limit:10737418240}")
    private Long defaultStorageLimit;
    
    /**
     * 临时文件存储路径
     */
    private static final String TEMP_PATH = "temp";
    
    /**
     * 分片大小，默认5MB
     */
    private static final long CHUNK_SIZE = 5 * 1024 * 1024;
    
    @Override
    @Transactional
    public FileDetailResponse uploadFile(MultipartFile file, Long folderId, Long userId) {
        // 1. 验证文件
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.FILE_IS_EMPTY);
        }
        
        // 2. 验证文件大小
        if (file.getSize() > maxFileSize) {
            throw new BusinessException(ErrorCode.FILE_SIZE_EXCEED);
        }
        
        // 3. 验证存储空间
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        
        Long usedStorage = fileRepository.sumFileSizeByUserId(userId);
        Long storageLimit = user.getStorageLimit() != null ? user.getStorageLimit() : defaultStorageLimit;
        
        if (usedStorage + file.getSize() > storageLimit) {
            throw new BusinessException(ErrorCode.STORAGE_FULL);
        }
        
        // 4. 计算文件MD5
        String fileMd5 = calculateMD5(file);
        String fileName = file.getOriginalFilename();
        String fileExt = getFileExtension(fileName);
        String fileType = getFileType(fileExt);
        
        // 5. 生成存储路径
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM"));
        String uuidFileName = UUID.randomUUID().toString().replace("-", "");
        String storedFileName = uuidFileName + (fileExt.isEmpty() ? "" : "." + fileExt);
        String relativePath = "file/" + userId + "/" + datePath + "/" + storedFileName;
        String fullPath = localPath + "/" + relativePath;
        
        // 6. 保存文件
        try {
            Path filePath = Paths.get(fullPath);
            Files.createDirectories(filePath.getParent());
            file.transferTo(filePath);
        } catch (IOException e) {
            log.error("文件保存失败", e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_ERROR);
        }
        
        // 7. 创建文件记录
        File fileEntity = new File();
        fileEntity.setFileName(fileName);
        fileEntity.setFilePath("/" + relativePath);
        fileEntity.setFileSize(file.getSize());
        fileEntity.setFileExt(fileExt);
        fileEntity.setFileMd5(fileMd5);
        fileEntity.setFileType(fileType);
        fileEntity.setFolderId(folderId != null ? folderId : Constants.ROOT_FOLDER_ID);
        fileEntity.setUserId(userId);
        fileEntity.setIsStarred(Constants.STARRED_NO);
        fileEntity.setStatus(Constants.STATUS_NORMAL);
        
        File savedFile = fileRepository.save(fileEntity);
        
        // 8. 更新用户存储空间
        updateUserStorageUsed(userId);
        
        return convertToDetailResponse(savedFile, userId);
    }
    
    @Override
    @Transactional
    public InitUploadResponse initChunkUpload(InitUploadRequest request, Long userId) {
        if (request.getFileSize() > maxFileSize) {
            throw new BusinessException(ErrorCode.FILE_SIZE_EXCEED);
        }
        // 1. 验证存储空间
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        
        Long usedStorage = fileRepository.sumFileSizeByUserId(userId);
        Long storageLimit = user.getStorageLimit() != null ? user.getStorageLimit() : defaultStorageLimit;
        
        if (usedStorage + request.getFileSize() > storageLimit) {
            throw new BusinessException(ErrorCode.STORAGE_FULL);
        }
        
        // 2. 获取文件扩展名
        String fileExt = getFileExtension(request.getFileName());
        
        // 3. 检查是否已存在相同的上传任务（根据 fileMd5 + userId + status=0 判重，支持断点续传）
        Optional<UploadTask> existingTask = uploadTaskRepository
                .findByFileMd5AndUserIdAndStatus(request.getFileMd5(), userId, 0);
        
        if (existingTask.isPresent()) {
            UploadTask task = existingTask.get();
            List<Integer> uploadedChunks = parseUploadedChunks(task.getUploadedChunks());
            log.info("找到已有上传任务，复用 uploadId={}, 已上传分片数={}", task.getUploadId(), uploadedChunks.size());
            return InitUploadResponse.builder()
                    .uploadId(task.getUploadId())
                    .uploadedChunks(uploadedChunks)
                    .build();
        }
        
        // 4. 生成上传ID并创建新任务
        String uploadId = UUID.randomUUID().toString().replace("-", "");
        UploadTask task = new UploadTask();
        task.setUploadId(uploadId);
        task.setUserId(userId);
        task.setFileName(request.getFileName());
        task.setFileSize(request.getFileSize());
        task.setFileMd5(request.getFileMd5());
        task.setFileExt(fileExt);
        task.setTotalChunks(request.getTotalChunks());
        task.setUploadedChunks("");
        task.setFolderId(request.getFolderId() != null ? request.getFolderId() : Constants.ROOT_FOLDER_ID);
        task.setStatus(0);  // 上传中
        uploadTaskRepository.save(task);
        
        log.info("创建新上传任务: uploadId={}", uploadId);
        return InitUploadResponse.builder()
                .uploadId(uploadId)
                .uploadedChunks(new ArrayList<>())
                .build();
    }
    
    @Override
    @Transactional
    public void uploadChunk(String uploadId, Integer chunkIndex, MultipartFile chunk, Long userId) {
        // 1. 使用悲观锁查询任务，确保并发安全
        UploadTask task = uploadTaskRepository.findByUploadIdAndUserIdWithLock(uploadId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UPLOAD_TASK_NOT_FOUND));
        
        if (task.getStatus() != 0) {
            throw new BusinessException(ErrorCode.UPLOAD_TASK_EXPIRED);
        }
        
        // 2. 验证分片索引
        if (chunkIndex < 0 || chunkIndex >= task.getTotalChunks()) {
            throw new BusinessException(ErrorCode.INVALID_CHUNK_INDEX);
        }
        
        // 3. 保存分片到临时目录
        String tempDir = localPath + "/" + TEMP_PATH + "/" + uploadId;
        String chunkFileName = "chunk_" + String.format("%06d", chunkIndex) + ".tmp";
        String chunkPath = tempDir + "/" + chunkFileName;
        
        try {
            Path path = Paths.get(tempDir);
            if (!Files.exists(path)) {
                Files.createDirectories(path);
            }
            
            chunk.transferTo(Paths.get(chunkPath));
            
            // 4. 更新已上传的分片列表（由于使用悲观锁，可以安全地进行读-改-写操作）
            Set<Integer> uploadedChunks = new HashSet<>(parseUploadedChunks(task.getUploadedChunks()));
            uploadedChunks.add(chunkIndex);
            task.setUploadedChunks(uploadedChunks.stream()
                    .sorted()
                    .map(String::valueOf)
                    .collect(Collectors.joining(",")));
            uploadTaskRepository.save(task);
            
            // 生产环境：只在DEBUG模式下记录分片日志，避免日志过多
            if (log.isDebugEnabled()) {
                log.debug("分片上传成功: uploadId={}, chunkIndex={}", uploadId, chunkIndex);
            }
        } catch (IOException e) {
            log.error("分片保存失败: uploadId={}, chunkIndex={}", uploadId, chunkIndex, e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_ERROR);
        }
    }
    
    @Override
    @Transactional
    public FileDetailResponse mergeChunks(MergeRequest request, Long userId) {
        // 1. 验证上传任务
        UploadTask task = uploadTaskRepository.findByUploadIdAndUserId(request.getUploadId(), userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UPLOAD_TASK_NOT_FOUND));
        
        if (task.getStatus() != 0) {
            throw new BusinessException(ErrorCode.UPLOAD_TASK_EXPIRED);
        }
        
        // 2. 验证分片是否全部上传
        Set<Integer> uploadedChunks = new HashSet<>(parseUploadedChunks(task.getUploadedChunks()));
        if (uploadedChunks.size() != task.getTotalChunks()) {
            throw new BusinessException(ErrorCode.CHUNKS_INCOMPLETE);
        }
        
        // 3. 生成最终文件路径
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM"));
        String uuidFileName = UUID.randomUUID().toString().replace("-", "");
        String storedFileName = uuidFileName + (task.getFileExt().isEmpty() ? "" : "." + task.getFileExt());
        String relativePath = "file/" + userId + "/" + datePath + "/" + storedFileName;
        String fullPath = localPath + "/" + relativePath;
        
        // 4. 合并分片
        try {
            Path filePath = Paths.get(fullPath);
            Files.createDirectories(filePath.getParent());
            
            try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(filePath))) {
                for (int i = 0; i < task.getTotalChunks(); i++) {
                    String chunkFileName = "chunk_" + String.format("%06d", i) + ".tmp";
                    String chunkPath = localPath + "/" + TEMP_PATH + "/" + task.getUploadId() + "/" + chunkFileName;
                    
                    Path chunkFile = Paths.get(chunkPath);
                    if (!Files.exists(chunkFile)) {
                        throw new BusinessException(ErrorCode.CHUNK_FILE_MISSING);
                    }
                    
                    try (InputStream in = new BufferedInputStream(Files.newInputStream(chunkFile))) {
                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        while ((bytesRead = in.read(buffer)) != -1) {
                            out.write(buffer, 0, bytesRead);
                        }
                    }
                }
            }
            
            // 5. 验证文件MD5
            String actualMd5 = calculateMD5(Paths.get(fullPath));
            if (!actualMd5.equals(task.getFileMd5())) {
                Files.deleteIfExists(filePath);
                throw new BusinessException(ErrorCode.FILE_MD5_MISMATCH);
            }
            
            // 6. 创建文件记录
            File fileEntity = new File();
            fileEntity.setFileName(request.getFileName());
            fileEntity.setFilePath("/" + relativePath);
            fileEntity.setFileSize(task.getFileSize());
            fileEntity.setFileExt(task.getFileExt());
            fileEntity.setFileMd5(task.getFileMd5());
            fileEntity.setFileType(getFileType(task.getFileExt()));
            fileEntity.setFolderId(request.getFolderId() != null ? request.getFolderId() : task.getFolderId());
            fileEntity.setUserId(userId);
            fileEntity.setIsStarred(Constants.STARRED_NO);
            fileEntity.setStatus(Constants.STATUS_NORMAL);
            
            File savedFile = fileRepository.save(fileEntity);
            
            // 7. 清理临时文件
            cleanupTempFiles(task.getUploadId());
            
            // 8. 更新任务状态
            task.setStatus(1);  // 已完成
            uploadTaskRepository.save(task);
            
            log.info("文件合并成功: uploadId={}, fileId={}", task.getUploadId(), savedFile.getId());
            
            // 9. 更新用户存储空间
            updateUserStorageUsed(userId);
            
            return convertToDetailResponse(savedFile, userId);
            
        } catch (IOException e) {
            log.error("文件合并失败: uploadId={}", task.getUploadId(), e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_ERROR);
        }
    }
    
    @Override
    public InitUploadResponse getUploadStatus(String uploadId, Long userId) {
        UploadTask task = uploadTaskRepository.findByUploadIdAndUserId(uploadId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UPLOAD_TASK_NOT_FOUND));
        
        if (task.getStatus() != 0) {
            throw new BusinessException(ErrorCode.UPLOAD_TASK_EXPIRED);
        }
        
        return InitUploadResponse.builder()
                .uploadId(uploadId)
                .uploadedChunks(parseUploadedChunks(task.getUploadedChunks()))
                .build();
    }
    
    /**
     * 解析已上传的分片列表
     */
    private List<Integer> parseUploadedChunks(String uploadedChunks) {
        if (uploadedChunks == null || uploadedChunks.isEmpty()) {
            return new ArrayList<>();
        }
        return Arrays.stream(uploadedChunks.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::parseInt)
                .sorted()
                .collect(Collectors.toList());
    }
    
    /**
     * 清理临时分片文件
     */
    private void cleanupTempFiles(String uploadId) {
        String tempDir = localPath + "/" + TEMP_PATH + "/" + uploadId;
        try {
            Path path = Paths.get(tempDir);
            if (Files.exists(path)) {
                Files.walk(path)
                        .sorted((a, b) -> b.compareTo(a))
                        .forEach(p -> {
                            try {
                                Files.delete(p);
                            } catch (IOException e) {
                                log.warn("删除临时文件失败: {}", p);
                            }
                        });
            }
        } catch (IOException e) {
            log.warn("清理临时文件失败: uploadId={}", uploadId, e);
        }
    }
    
    /**
     * 计算文件MD5（基于Path）
     */
    private String calculateMD5(Path filePath) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            try (InputStream in = new BufferedInputStream(Files.newInputStream(filePath))) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = in.read(buffer)) != -1) {
                    md.update(buffer, 0, bytesRead);
                }
            }
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("MD5算法不存在", e);
        }
    }
    
    @Override
    public FileDetailResponse checkFile(CheckFileRequest request, Long userId) {
        FileDetailResponse response = new FileDetailResponse();
        
        // 1. 先检查是否有正常状态的文件（秒传）
        List<File> existingFiles = fileRepository.findByFileMd5AndUserIdAndStatus(
                request.getFileMd5(), userId, Constants.STATUS_NORMAL);
        
        if (!existingFiles.isEmpty()) {
            // 文件已存在，取最新的一个执行秒传
            File file = existingFiles.get(0);
            
            // 如果目标文件夹不同，需要复制一份
            if (!Objects.equals(file.getFolderId(), request.getFolderId())) {
                fileRepository.save(createFileCopy(file, request.getFolderId(), userId));
            }
            
            response.setIsSecondUpload(true);
            response.setFileName(file.getFileName());
            response.setFileSize(file.getFileSize());
            return response;
        }
        
        // 2. 检查是否有已删除的相同文件（可恢复）
        List<File> deletedFiles = fileRepository.findByFileMd5AndUserIdAndStatus(
                request.getFileMd5(), userId, Constants.STATUS_DISABLED);
        
        if (!deletedFiles.isEmpty()) {
            // 取最新的已删除文件进行恢复
            File file = deletedFiles.get(0);
            
            // 恢复文件：更新状态和文件夹位置
            file.setStatus(Constants.STATUS_NORMAL);
            file.setFolderId(request.getFolderId());
            fileRepository.save(file);
            
            response.setIsSecondUpload(true);
            response.setFileName(file.getFileName());
            response.setFileSize(file.getFileSize());
            return response;
        }
        
        // 3. 需要全新上传
        response.setIsSecondUpload(false);
        return response;
    }
    
    @Override
    public FileListResponse listFiles(Long folderId, Long userId, Integer page, Integer size) {
        folderId = folderId != null ? folderId : Constants.ROOT_FOLDER_ID;
        page = page != null && page > 0 ? page : 1;
        size = size != null && size > 0 ? size : 20;
        
        List<File> files = fileRepository.findByUserIdAndFolderIdAndStatus(userId, folderId, Constants.STATUS_NORMAL);
        return buildPagedResponse(files, page, size);
    }
    
    @Override
    public FileDetailResponse getFileDetail(Long fileId, Long userId) {
        File file = fileRepository.findByIdAndUserId(fileId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
        
        if (!Objects.equals(file.getStatus(), Constants.STATUS_NORMAL)) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
        
        return convertToDetailResponse(file, userId);
    }
    
    @Override
    @Transactional
    public void deleteFile(Long fileId, Long userId) {
        File file = fileRepository.findByIdAndUserId(fileId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
        
        if (!Objects.equals(file.getStatus(), Constants.STATUS_NORMAL)) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }
        
        // 创建回收站记录
        RecycleBin recycleBin = new RecycleBin();
        recycleBin.setFileId(file.getId());
        recycleBin.setFileName(file.getFileName());
        recycleBin.setOriginalPath(file.getFilePath());
        recycleBin.setFileSize(file.getFileSize());
        recycleBin.setDeleteType(Constants.DELETE_TYPE_FILE);
        recycleBin.setUserId(userId);
        recycleBin.setExpireTime(LocalDateTime.now().plusDays(Constants.RECYCLEBin_DAYS));
        recycleBinRepository.save(recycleBin);
        
        // 更新文件状态
        file.setStatus(Constants.STATUS_DISABLED);
        fileRepository.save(file);
        
        // 更新用户存储空间
        updateUserStorageUsed(userId);
    }
    
    @Override
    @Transactional
    public Map<String, Integer> batchDeleteFiles(Long[] fileIds, Long userId) {
        int successCount = 0;
        int failCount = 0;
        
        for (Long fileId : fileIds) {
            try {
                deleteFile(fileId, userId);
                successCount++;
            } catch (Exception e) {
                log.error("批量删除文件失败: {}", fileId, e);
                failCount++;
            }
        }
        
        Map<String, Integer> result = new HashMap<>();
        result.put("successCount", successCount);
        result.put("failCount", failCount);
        return result;
    }
    
    @Override
    @Transactional
    public void moveFile(MoveFileRequest request, Long userId) {
        // 验证目标文件夹存在
        if (!request.getTargetFolderId().equals(Constants.ROOT_FOLDER_ID)) {
            folderRepository.findByIdAndUserId(request.getTargetFolderId(), userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));
        }
        
        for (Long fileId : request.getFileIds()) {
            File file = fileRepository.findByIdAndUserId(fileId, userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
            
            // 检查目标文件夹是否已存在同名文件
            boolean exists = fileRepository.existsByFolderIdAndFileNameAndUserIdAndStatus(
                    request.getTargetFolderId(), file.getFileName(), userId, Constants.STATUS_NORMAL);
            
            if (exists) {
                throw new BusinessException(ErrorCode.PARAM_ERROR.getCode(), 
                        "目标文件夹已存在同名文件：" + file.getFileName());
            }
            
            file.setFolderId(request.getTargetFolderId());
            fileRepository.save(file);
        }
    }
    
    @Override
    @Transactional
    public Map<String, Integer> copyFile(CopyFileRequest request, Long userId) {
        int successCount = 0;
        int failCount = 0;
        
        // 验证目标文件夹存在
        if (!request.getTargetFolderId().equals(Constants.ROOT_FOLDER_ID)) {
            folderRepository.findByIdAndUserId(request.getTargetFolderId(), userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FOLDER_NOT_FOUND));
        }
        
        for (Long fileId : request.getFileIds()) {
            try {
                File sourceFile = fileRepository.findByIdAndUserId(fileId, userId)
                        .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
                
                // 验证存储空间
                User user = userRepository.findById(userId)
                        .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
                
                Long usedStorage = fileRepository.sumFileSizeByUserId(userId);
                Long storageLimit = user.getStorageLimit() != null ? user.getStorageLimit() : defaultStorageLimit;
                
                if (usedStorage + sourceFile.getFileSize() > storageLimit) {
                    throw new BusinessException(ErrorCode.STORAGE_FULL);
                }
                
                fileRepository.save(createFileCopy(sourceFile, request.getTargetFolderId(), userId));
                successCount++;
            } catch (Exception e) {
                log.error("复制文件失败: {}", fileId, e);
                failCount++;
            }
        }
        
        Map<String, Integer> result = new HashMap<>();
        result.put("successCount", successCount);
        result.put("failCount", failCount);
        return result;
    }
    
    @Override
    @Transactional
    public FileDetailResponse renameFile(RenameFileRequest request, Long userId) {
        File file = fileRepository.findByIdAndUserId(request.getId(), userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        // 更新文件名（保留扩展名）
        String newFileName = request.getNewFileName();
        if (!file.getFileExt().isEmpty() && !newFileName.endsWith("." + file.getFileExt())) {
            newFileName = newFileName + "." + file.getFileExt();
        }

        file.setFileName(newFileName);
        File savedFile = fileRepository.save(file);

        return convertToDetailResponse(savedFile, userId);
    }

    @Override
    @Transactional
    public Long copyFileFromShare(Long sourceFileId, Long targetFolderId, Long userId) {
        // 查询源文件（不限制用户ID，因为可能是分享者的文件）
        File sourceFile = fileRepository.findById(sourceFileId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        // 验证文件状态
        if (!Constants.STATUS_NORMAL.equals(sourceFile.getStatus())) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }

        // 验证存储空间
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        Long usedStorage = fileRepository.sumFileSizeByUserId(userId);
        Long storageLimit = user.getStorageLimit() != null ? user.getStorageLimit() : defaultStorageLimit;

        if (usedStorage + sourceFile.getFileSize() > storageLimit) {
            throw new BusinessException(ErrorCode.STORAGE_FULL);
        }

        // 复制文件
        File newFile = createFileCopy(sourceFile, targetFolderId, userId);
        File savedFile = fileRepository.save(newFile);
        return savedFile.getId();
    }

    @Override
    @Transactional
    public FileDetailResponse toggleStar(Long fileId, Long userId) {
        File file = fileRepository.findByIdAndUserId(fileId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
        
        // 切换收藏状态
        file.setIsStarred(file.getIsStarred().equals(Constants.STARRED_YES) 
                ? Constants.STARRED_NO : Constants.STARRED_YES);
        
        File savedFile = fileRepository.save(file);
        return convertToDetailResponse(savedFile, userId);
    }
    
    @Override
    public FileListResponse getStarredFiles(Long userId, Integer page, Integer size) {
        page = page != null && page > 0 ? page : 1;
        size = size != null && size > 0 ? size : 20;
        
        List<File> files = fileRepository.findByUserIdAndIsStarredAndStatus(userId, Constants.STARRED_YES, Constants.STATUS_NORMAL);
        return buildPagedResponse(files, page, size);
    }
    
    @Override
    public FileListResponse searchFiles(String keyword, Long userId, Long folderId, Integer page, Integer size) {
        page = page != null && page > 0 ? page : 1;
        size = size != null && size > 0 ? size : 20;
        
        // 获取用户所有正常文件
        List<File> allFiles = fileRepository.findByUserIdAndStatus(userId, Constants.STATUS_NORMAL);
        
        // 过滤
        List<File> filteredFiles = allFiles.stream()
                .filter(f -> f.getFileName().toLowerCase().contains(keyword.toLowerCase()))
                .filter(f -> folderId == null || folderId == 0 || Objects.equals(f.getFolderId(), folderId))
                .collect(Collectors.toList());
        
        return buildPagedResponse(filteredFiles, page, size);
    }

    @Override
    public FileListResponse getRecentFiles(Long userId, Integer size) {
        size = size != null && size > 0 ? size : 10;

        List<File> files = fileRepository.findByUserIdAndStatusOrderByUpdateTimeDesc(userId, Constants.STATUS_NORMAL);

        // 取前 size 个
        List<File> recentFiles = files.stream().limit(size).collect(Collectors.toList());

        FileListResponse response = new FileListResponse();
        response.setList(recentFiles.stream()
                .map(this::convertToListInfo)
                .collect(Collectors.toList()));
        response.setTotal((long) recentFiles.size());
        response.setPage(1);
        response.setSize(size);
        return response;
    }

    // ========== 私有方法 ==========
    
    /**
     * 创建文件副本
     */
    private File createFileCopy(File source, Long targetFolderId, Long userId) {
        File newFile = new File();
        // 复制文件时保持原文件名，添加"副本"前缀以区分
        String copyFileName = generateCopyFileName(source.getFileName());
        newFile.setFileName(copyFileName);
        newFile.setFilePath(source.getFilePath());
        newFile.setFileSize(source.getFileSize());
        newFile.setFileExt(source.getFileExt());
        newFile.setFileMd5(source.getFileMd5());
        newFile.setFileType(source.getFileType());
        newFile.setFolderId(targetFolderId);
        newFile.setUserId(userId);
        newFile.setIsStarred(Constants.STARRED_NO);
        newFile.setStatus(Constants.STATUS_NORMAL);
        return newFile;
    }
    
    /**
     * 生成副本文件名
     */
    private String generateCopyFileName(String originalFileName) {
        String baseName = originalFileName;
        String extension = "";
        int dotIndex = originalFileName.lastIndexOf(".");
        if (dotIndex > 0) {
            baseName = originalFileName.substring(0, dotIndex);
            extension = originalFileName.substring(dotIndex);
        }
        
        // 生成带时间戳的文件名
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));
        return baseName + "_副本_" + timestamp + extension;
    }
    
    /**
     * 分页并转换文件列表
     */
    private FileListResponse buildPagedResponse(List<File> files, int page, int size) {
        int start = (page - 1) * size;
        int end = Math.min(start + size, files.size());
        List<File> pagedFiles = start < files.size() ? files.subList(start, end) : Collections.emptyList();
        
        FileListResponse response = new FileListResponse();
        response.setList(pagedFiles.stream()
                .map(this::convertToListInfo)
                .collect(Collectors.toList()));
        response.setTotal((long) files.size());
        response.setPage(page);
        response.setSize(size);
        return response;
    }
    
    /**
     * 计算文件MD5
     */
    private String calculateMD5(MultipartFile file) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(file.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException | IOException e) {
            log.error("计算MD5失败", e);
            return UUID.randomUUID().toString().replace("-", "");
        }
    }
    
    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return "";
        }
        int lastDotIndex = fileName.lastIndexOf(".");
        if (lastDotIndex == -1 || lastDotIndex == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(lastDotIndex + 1).toLowerCase();
    }
    
    /**
     * 获取文件类型
     */
    private String getFileType(String extension) {
        if (extension == null || extension.isEmpty()) {
            return Constants.FILE_TYPE_OTHER;
        }
        
        extension = extension.toLowerCase();
        
        if (Arrays.asList(Constants.IMAGE_EXTENSIONS).contains(extension)) {
            return Constants.FILE_TYPE_IMAGE;
        } else if (Arrays.asList(Constants.VIDEO_EXTENSIONS).contains(extension)) {
            return Constants.FILE_TYPE_VIDEO;
        } else if (Arrays.asList(Constants.AUDIO_EXTENSIONS).contains(extension)) {
            return Constants.FILE_TYPE_AUDIO;
        } else if (Arrays.asList(Constants.DOC_EXTENSIONS).contains(extension)) {
            return Constants.FILE_TYPE_DOC;
        }
        
        return Constants.FILE_TYPE_OTHER;
    }
    
    /**
     * 格式化文件大小
     */
    private String formatFileSize(Long size) {
        if (size == null || size == 0) {
            return "0 B";
        }
        
        String[] units = {"B", "KB", "MB", "GB", "TB"};
        int unitIndex = 0;
        double fileSize = size.doubleValue();
        
        while (fileSize >= 1024 && unitIndex < units.length - 1) {
            fileSize /= 1024;
            unitIndex++;
        }
        
        return String.format("%.2f %s", fileSize, units[unitIndex]);
    }
    
    /**
     * 转换为列表信息
     */
    private FileListResponse.FileInfo convertToListInfo(File file) {
        FileListResponse.FileInfo info = new FileListResponse.FileInfo();
        info.setId(file.getId());
        info.setFileName(file.getFileName());
        info.setFileSize(file.getFileSize());
        info.setFileSizeStr(formatFileSize(file.getFileSize()));
        info.setFileType(file.getFileType());
        info.setFileExt(file.getFileExt());
        info.setFolderId(file.getFolderId());
        info.setIsStarred(file.getIsStarred());
        info.setCreatedAt(formatDateTime(file.getCreateTime()));
        info.setUpdatedAt(formatDateTime(file.getUpdateTime()));
        return info;
    }
    
    /**
     * 转换为详情响应
     */
    private FileDetailResponse convertToDetailResponse(File file, Long userId) {
        FileDetailResponse response = new FileDetailResponse();
        response.setId(file.getId());
        response.setFileName(file.getFileName());
        response.setFilePath(file.getFilePath());
        response.setFileSize(file.getFileSize());
        response.setFileSizeStr(formatFileSize(file.getFileSize()));
        response.setFileType(file.getFileType());
        response.setFileExt(file.getFileExt());
        response.setFileMd5(file.getFileMd5());
        response.setFolderId(file.getFolderId());
        response.setFolderName(file.getFolderId().equals(Constants.ROOT_FOLDER_ID) 
                ? "根目录" : getFolderName(file.getFolderId(), userId));
        response.setIsStarred(file.getIsStarred());
        response.setCreatedAt(formatDateTime(file.getCreateTime()));
        response.setUpdatedAt(formatDateTime(file.getUpdateTime()));
        return response;
    }
    
    /**
     * 获取文件夹名称
     */
    private String getFolderName(Long folderId, Long userId) {
        if (folderId == null || folderId.equals(Constants.ROOT_FOLDER_ID)) {
            return "根目录";
        }
        return folderRepository.findByIdAndUserId(folderId, userId)
                .map(Folder::getFolderName)
                .orElse("未知文件夹");
    }
    
    /**
     * 格式化日期时间
     */
    private String formatDateTime(LocalDateTime dateTime) {
        if (dateTime == null) {
            return null;
        }
        return dateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    @Override
    public ResponseEntity<Resource> downloadFile(Long fileId, Long userId, String range) {
        // 1. 获取文件信息
        File file = fileRepository.findByIdAndUserId(fileId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));

        if (!Objects.equals(file.getStatus(), Constants.STATUS_NORMAL)) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }

        // 2. 获取文件完整路径
        String fullPath = localPath + file.getFilePath();
        java.io.File physicalFile = new java.io.File(fullPath);

        if (!physicalFile.exists() || !physicalFile.isFile()) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }

        Resource resource = new FileSystemResource(physicalFile);

        // 3. 处理断点续传
        if (range != null && !range.isEmpty()) {
            return handleRangeRequest(physicalFile, file.getFileName(), range);
        }

        // 4. 返回完整文件
        return ResponseEntity.ok()
                .contentType(getMediaType(file.getFileExt()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + encodeFileName(file.getFileName()) + "\"")
                .contentLength(physicalFile.length())
                .body(resource);
    }

    @Override
    public void batchDownloadFiles(Long[] fileIds, Long userId, HttpServletResponse response) {
        // 限制批量下载数量
        if (fileIds == null || fileIds.length == 0) {
            throw new BusinessException(ErrorCode.PARAM_ERROR);
        }
        if (fileIds.length > 100) {
            throw new BusinessException(ErrorCode.PARAM_ERROR.getCode(), "批量下载文件数量不能超过100个");
        }

        // 1. 获取所有文件
        List<File> files = new ArrayList<>();
        for (Long fileId : fileIds) {
            File file = fileRepository.findByIdAndUserId(fileId, userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.FILE_NOT_FOUND));
            if (Constants.STATUS_NORMAL.equals(file.getStatus())) {
                files.add(file);
            }
        }

        if (files.isEmpty()) {
            throw new BusinessException(ErrorCode.FILE_NOT_FOUND);
        }

        // 2. 流式写入 response（不落盘，无临时文件）
        try {
            response.setContentType("application/zip");
            response.setCharacterEncoding("UTF-8");
            response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"files.zip\"");

            try (ZipOutputStream zos = new ZipOutputStream(response.getOutputStream())) {
                for (File file : files) {
                    String fullPath = localPath + file.getFilePath();
                    java.io.File physicalFile = new java.io.File(fullPath);

                    if (physicalFile.exists() && physicalFile.isFile()) {
                        addFileToZip(zos, physicalFile, file.getFileName());
                        zos.flush();  // 每写完一个文件就刷新给客户端
                    }
                }
            }
        } catch (IOException e) {
            log.error("批量下载流式写入失败", e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    /**
     * 处理 Range 请求（断点续传）
     */
    private ResponseEntity<Resource> handleRangeRequest(java.io.File physicalFile, String fileName, String rangeHeader) {
        try {
            long fileLength = physicalFile.length();
            long rangeStart = 0;
            long rangeEnd = fileLength - 1;

            // 解析 Range 头
            if (rangeHeader.startsWith("bytes=")) {
                String[] ranges = rangeHeader.substring(6).split("-");
                if (!ranges[0].isEmpty()) {
                    rangeStart = Long.parseLong(ranges[0]);
                }
                if (ranges.length > 1 && !ranges[1].isEmpty()) {
                    rangeEnd = Long.parseLong(ranges[1]);
                }
            }

            // 验证范围
            rangeStart = Math.max(0, rangeStart);
            rangeEnd = Math.min(fileLength - 1, rangeEnd);

            if (rangeStart > rangeEnd) {
                return ResponseEntity.badRequest().build();
            }

            final long start = rangeStart;
            final long end = rangeEnd;
            final long contentLength = end - start + 1;

            // 创建支持跳过的自定义 InputStream
            InputStream inputStream = new FileInputStream(physicalFile) {
                @Override
                public long skip(long n) throws IOException {
                    if (n <= 0) {
                        return 0;
                    }
                    long skipped = super.skip(n);
                    if (skipped < n) {
                        // 如果父类skip不够，用seek补充
                        long newPos = getChannel().position() + (n - skipped);
                        getChannel().position(newPos);
                        skipped = n;
                    }
                    return skipped;
                }
            };

            // 跳过到起始位置
            inputStream.skip(start);

            // 使用自定义 Resource，确保 contentLength() 返回正确的分片大小
            final long rangeContentLength = contentLength;
            Resource resource = new org.springframework.core.io.InputStreamResource(inputStream) {
                @Override
                public String getFilename() {
                    return fileName;
                }
                
                @Override
                public long contentLength() throws IOException {
                    // 关键：必须返回分片的实际大小，而不是整个文件的大小
                    // 这样 Spring 才会只读取指定长度的数据
                    return rangeContentLength;
                }
            };

            return ResponseEntity.status(206)
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + encodeFileName(fileName) + "\"")
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .header(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + end + "/" + fileLength)
                    .contentLength(contentLength)
                    .body(resource);

        } catch (IOException e) {
            log.error("Range请求处理失败", e);
            return ResponseEntity.status(500).build();
        }
    }

    /**
     * 添加文件到ZIP
     */
    private void addFileToZip(ZipOutputStream zos, java.io.File file, String entryName) throws IOException {
        ZipEntry entry = new ZipEntry(entryName);
        entry.setSize(file.length());
        zos.putNextEntry(entry);

        try (FileInputStream fis = new FileInputStream(file)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = fis.read(buffer)) != -1) {
                zos.write(buffer, 0, bytesRead);
            }
        }

        zos.closeEntry();
    }

    /**
     * 根据扩展名获取媒体类型
     */
    private MediaType getMediaType(String extension) {
        if (extension == null || extension.isEmpty()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }

        extension = extension.toLowerCase();
        String mimeType = FileUtil.getMimeType("." + extension);
        if (mimeType != null) {
            try {
                return MediaType.parseMediaType(mimeType);
            } catch (Exception ignored) {
            }
        }

        return MediaType.APPLICATION_OCTET_STREAM;
    }

    /**
     * 编码文件名（支持中文）
     */
    private String encodeFileName(String fileName) {
        try {
            return java.net.URLEncoder.encode(fileName, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return fileName;
        }
    }
    
    /**
     * 更新用户已用存储空间
     * 动态计算所有正常状态文件的总大小，并更新到 user 表
     */
    private void updateUserStorageUsed(Long userId) {
        try {
            Long totalSize = fileRepository.sumFileSizeByUserId(userId);
            if (totalSize == null) {
                totalSize = 0L;
            }
            
            // 更新 user 表的 storage_used 字段
            userRepository.updateStorageUsed(userId, totalSize);
            
            log.debug("更新用户存储空间: userId={}, storageUsed={}", userId, totalSize);
        } catch (Exception e) {
            log.error("更新用户存储空间失败: userId={}", userId, e);
            // 不抛出异常，避免影响主流程
        }
    }
}
