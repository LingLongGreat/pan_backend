package com.pan.repository;

import com.pan.entity.File;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import com.pan.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Optional;

@Repository
public interface FileRepository extends JpaRepository<File, Long>, JpaSpecificationExecutor<File> {

    List<File> findByUserIdAndFolderIdAndStatus(Long userId, Long folderId, Integer status);

    List<File> findByUserIdAndFolderId(Long userId, Long folderId);

    List<File> findByUserIdAndFolderIdAndFileName(Long userId, Long folderId, String fileName);
    
    List<File> findByUserIdAndFolderIdAndFileNameAndStatus(Long userId, Long folderId, String fileName, Integer status);
    
    List<File> findByUserIdAndIsStarredAndStatus(Long userId, Integer isStarred, Integer status);

    Optional<File> findByIdAndUserId(Long id, Long userId);

    Optional<File> findByFileMd5AndUserId(String fileMd5, Long userId);

    /**
     * 查找用户指定MD5的所有正常状态文件（用于秒传）
     * 由于移除了唯一约束，同一用户可能有多个相同MD5的文件，返回List
     */
    List<File> findByFileMd5AndUserIdAndStatus(String fileMd5, Long userId, Integer status);

    @Query("SELECT COALESCE(SUM(f.fileSize), 0) FROM File f WHERE f.userId = :userId AND f.status = :status")
    Long sumSizeByUserIdAndStatus(@Param("userId") Long userId, @Param("status") Integer status);

    @Query("SELECT COUNT(f) FROM File f WHERE f.userId = :userId AND f.status = :status")
    Integer countByUserIdAndStatus(@Param("userId") Long userId, @Param("status") Integer status);

    @Query("SELECT COALESCE(SUM(f.fileSize), 0) FROM File f WHERE f.userId = :userId AND f.status = 1")
    Long sumFileSizeByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(f) FROM File f WHERE f.folderId = :folderId AND f.status = :status")
    Integer countByFolderIdAndStatus(@Param("folderId") Long folderId, @Param("status") Integer status);

    @Modifying
    @Query("UPDATE File f SET f.status = 0 WHERE f.id = :id AND f.userId = :userId")
    void moveToRecycleBin(@Param("id") Long id, @Param("userId") Long userId);

    @Modifying
    @Query("UPDATE File f SET f.status = 0, f.folderId = :folderId WHERE f.id = :id AND f.userId = :userId")
    void updateFolderId(@Param("id") Long id, @Param("folderId") Long folderId, @Param("userId") Long userId);

    List<File> findByUserIdAndStatus(Long userId, Integer status);

    List<File> findByUserIdAndStatusOrderByUpdateTimeDesc(Long userId, Integer status);

    /**
     * 检查是否有其他文件记录引用相同的物理文件路径
     */
    @Query("SELECT COUNT(f) FROM File f WHERE f.filePath = :filePath AND f.status = :status AND f.id <> :excludeId")
    Integer countByFilePathExcludingId(@Param("filePath") String filePath, @Param("excludeId") Long excludeId, @Param("status") Integer status);

    /**
     * 批量查询指定文件夹下的所有文件（一次查询覆盖多个文件夹）
     */
    @Query("SELECT f FROM File f WHERE f.folderId IN :folderIds AND f.status = :status")
    List<File> findByFolderIdsAndStatus(@Param("folderIds") List<Long> folderIds, @Param("status") Integer status);

    /**
     * 检查指定文件夹中是否存在同名文件
     */
    @Query("SELECT COUNT(f) > 0 FROM File f WHERE f.folderId = :folderId AND f.fileName = :fileName AND f.userId = :userId AND f.status = :status")
    boolean existsByFolderIdAndFileNameAndUserIdAndStatus(
            @Param("folderId") Long folderId,
            @Param("fileName") String fileName,
            @Param("userId") Long userId,
            @Param("status") Integer status);

    // ============ Admin endpoints ============

    long count();

    @Query("SELECT COALESCE(SUM(f.fileSize), 0) FROM File f WHERE f.status = 1")
    long sumFileSize();

    @Query("SELECT f FROM File f WHERE f.status = 1 ORDER BY f.createTime DESC")
    Page<File> findAllFiles(Pageable pageable);

    @Query("SELECT f.fileType, COUNT(f), COALESCE(SUM(f.fileSize), 0) FROM File f WHERE f.status = 1 GROUP BY f.fileType")
    List<Object[]> getFileTypeStatsRaw();

    @Query("SELECT u.username, COALESCE(SUM(f.fileSize), 0) AS used FROM File f JOIN User u ON f.userId = u.id WHERE f.status = 1 GROUP BY f.userId, u.username ORDER BY used DESC")
    List<Object[]> getStorageTopUsersRaw(Pageable pageable);

    @Query("SELECT FUNCTION('DATE_FORMAT', f.createTime, '%Y-%m') AS month, COUNT(f), COALESCE(SUM(f.fileSize), 0) FROM File f GROUP BY month ORDER BY month")
    List<Object[]> getMonthlyUploadRaw();
}
