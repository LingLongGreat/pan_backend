package com.pan.repository;

import com.pan.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    Optional<User> findByPhone(String phone);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    boolean existsByEmailAndIdNot(String email, Long id);

    boolean existsByPhoneAndIdNot(String phone, Long id);
    
    /**
     * 更新用户已用存储空间
     */
    @Modifying
    @Query("UPDATE User u SET u.storageUsed = :storageUsed WHERE u.id = :userId")
    void updateStorageUsed(@Param("userId") Long userId, @Param("storageUsed") Long storageUsed);

    // ============ Admin endpoints ============

    Page<User> findByUsernameContainingOrEmailContaining(String keyword1, String keyword2, Pageable pageable);

    long countByStatus(Integer status);

    @Query("SELECT COALESCE(SUM(u.storageUsed), 0) FROM User u")
    long sumStorageUsed();

    @Query("SELECT FUNCTION('DATE_FORMAT', u.createTime, '%Y-%m') AS month, COUNT(u) FROM User u GROUP BY month ORDER BY month")
    List<Object[]> getMonthlyRegistrationRaw();

    long countByLastLoginTimeAfter(java.time.LocalDateTime since);

    long countByLastLoginTimeBetween(java.time.LocalDateTime start, java.time.LocalDateTime end);
}
