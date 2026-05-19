package com.pan.repository;

import com.pan.entity.RecycleBin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecycleBinRepository extends JpaRepository<RecycleBin, Long> {

    List<RecycleBin> findByUserIdAndDeleteType(Long userId, Integer deleteType);

    Optional<RecycleBin> findByFileIdAndUserId(Long fileId, Long userId);

    Optional<RecycleBin> findByFolderIdAndUserId(Long folderId, Long userId);

    List<RecycleBin> findByUserId(Long userId);

    @Query("SELECT r FROM RecycleBin r WHERE r.expireTime < :now")
    List<RecycleBin> findExpiredRecords(@Param("now") LocalDateTime now);

    @Modifying
    @Query("DELETE FROM RecycleBin r WHERE r.userId = :userId AND r.id IN :ids")
    void deleteByIds(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    @Modifying
    @Query("DELETE FROM RecycleBin r WHERE r.userId = :userId")
    void deleteAllByUserId(@Param("userId") Long userId);
    
    /**
     * 计算用户回收站中文件的总大小
     */
    @Query("SELECT COALESCE(SUM(r.fileSize), 0) FROM RecycleBin r WHERE r.userId = :userId AND r.deleteType = 1")
    Long sumFileSizeByUserId(@Param("userId") Long userId);
}
