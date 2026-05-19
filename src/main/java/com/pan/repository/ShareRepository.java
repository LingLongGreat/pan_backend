package com.pan.repository;

import com.pan.entity.Share;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Optional;

@Repository
public interface ShareRepository extends JpaRepository<Share, Long>, JpaSpecificationExecutor<Share> {

    Optional<Share> findByShareCode(String shareCode);

    List<Share> findByUserIdAndStatus(Long userId, Integer status);

    Optional<Share> findByShareCodeAndStatus(String shareCode, Integer status);

    // ============ Admin endpoints ============

    @Query("SELECT s FROM Share s ORDER BY s.createTime DESC")
    Page<Share> findAllShares(Pageable pageable);

    long countByStatus(Integer status);

    @Query("SELECT COALESCE(SUM(s.viewCount), 0) FROM Share s")
    long sumViewCount();

    @Query("SELECT COALESCE(SUM(s.downloadCount), 0) FROM Share s")
    long sumDownloadCount();
}
