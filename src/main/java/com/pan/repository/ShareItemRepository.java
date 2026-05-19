package com.pan.repository;

import com.pan.entity.ShareItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ShareItemRepository extends JpaRepository<ShareItem, Long> {

    List<ShareItem> findByShareId(Long shareId);

    List<ShareItem> findByShareIdAndItemType(Long shareId, Integer itemType);

    @Modifying
    @Query("DELETE FROM ShareItem si WHERE si.shareId = :shareId")
    void deleteByShareId(@Param("shareId") Long shareId);

    @Query("SELECT COUNT(si) FROM ShareItem si WHERE si.shareId = :shareId")
    Integer countByShareId(@Param("shareId") Long shareId);
}
