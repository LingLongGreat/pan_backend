package com.pan.repository;

import com.pan.entity.Folder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

@Repository
public interface FolderRepository extends JpaRepository<Folder, Long> {

    List<Folder> findByUserIdAndParentIdAndStatus(Long userId, Long parentId, Integer status);

    List<Folder> findByUserIdAndParentId(Long userId, Long parentId);

    List<Folder> findByUserIdAndParentIdAndFolderName(Long userId, Long parentId, String folderName);

    List<Folder> findByUserIdAndIsStarredAndStatus(Long userId, Integer isStarred, Integer status);

    Optional<Folder> findByIdAndUserId(Long id, Long userId);

    Optional<Folder> findByFolderNameAndParentIdAndUserId(String folderName, Long parentId, Long userId);

    Optional<Folder> findByFolderNameAndParentIdAndUserIdAndStatus(String folderName, Long parentId, Long userId, Integer status);

    boolean existsByFolderNameAndParentIdAndUserIdAndStatus(String folderName, Long parentId, Long userId, Integer status);

    List<Folder> findByUserIdAndStatus(Long userId, Integer status);

    @Modifying
    @Query("UPDATE Folder f SET f.status = 0 WHERE f.id = :id AND f.userId = :userId")
    void moveToRecycleBin(@Param("id") Long id, @Param("userId") Long userId);

    @Modifying
    @Query("UPDATE Folder f SET f.status = 0 WHERE f.id IN :ids AND f.userId = :userId")
    void batchMoveToRecycleBin(@Param("ids") List<Long> ids, @Param("userId") Long userId);

    @Query("SELECT COUNT(f) FROM Folder f WHERE f.userId = :userId AND f.status = :status")
    Integer countByUserIdAndStatus(@Param("userId") Long userId, @Param("status") Integer status);

    // 搜索文件夹
    @Query("SELECT f FROM Folder f WHERE f.userId = :userId AND f.status = 1 " +
           "AND f.folderName LIKE %:keyword%")
    Page<Folder> searchByName(@Param("userId") Long userId,
                              @Param("keyword") String keyword,
                              Pageable pageable);

    // 统计文件数量
    @Query("SELECT COUNT(f) FROM File f WHERE f.folderId = :folderId AND f.status = 1")
    Integer countFilesByFolderId(@Param("folderId") Long folderId);

    // 统计子文件夹数量
    @Query("SELECT COUNT(f) FROM Folder f WHERE f.parentId = :parentId AND f.status = 1")
    Integer countSubFolders(@Param("parentId") Long parentId);

    // 获取所有子文件夹ID（递归）
    @Query("SELECT f.id FROM Folder f WHERE f.userId = :userId AND f.parentId IN :parentIds AND f.status = 1")
    List<Long> findSubFolderIds(@Param("userId") Long userId, @Param("parentIds") List<Long> parentIds);

    // 根据ID列表查询
    @Query("SELECT f FROM Folder f WHERE f.id IN :ids AND f.status = 1")
    List<Folder> findByIds(@Param("ids") List<Long> ids);

    // 查找所有子孙文件夹（根据 folderPath 前缀匹配，一次查询覆盖整棵子树）
    @Query("SELECT f FROM Folder f WHERE f.userId = :userId AND f.status = 1 " +
           "AND (f.folderPath = :rootPath OR f.folderPath LIKE CONCAT(:rootPath, '/%'))")
    List<Folder> findDescendantsByPath(@Param("userId") Long userId, @Param("rootPath") String rootPath);

    // 带锁查询
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM Folder f WHERE f.id = :id AND f.userId = :userId")
    Optional<Folder> findByIdAndUserIdWithLock(@Param("id") Long id, @Param("userId") Long userId);
}
