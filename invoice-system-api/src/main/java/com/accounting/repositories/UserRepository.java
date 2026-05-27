package com.accounting.repositories;


import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.accounting.entities.UserEntity;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {
    //    Optional<UserEntity> findByUsername(String username);
    Optional<UserEntity> findByEmail(String email);
    Boolean existsByEmail(String email);
    Optional<UserEntity> findByGoogleId(String googleId);
//    Optional<UserEntity> findByFacebookId(String facebookId);

    // Spring Data JPA sẽ tự động tạo câu SQL: SELECT * FROM users WHERE email LIKE %search% OR full_name LIKE %search% LIMIT ... OFFSET ...
    Page<UserEntity> findByEmailContainingIgnoreCaseOrFullNameContainingIgnoreCase(
            String email, String fullName, Pageable pageable);

    // Tìm kiếm theo fullName hoặc email
    Page<UserEntity> findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
            String fullName, String email, Pageable pageable);

    // Lọc theo vai trò
    Page<UserEntity> findByRoleId(Long roleId, Pageable pageable);

    // Lọc theo trạng thái active/inactive
    Page<UserEntity> findByIsActive(Boolean isActive, Pageable pageable);

    // Đếm users được tạo trong khoảng thời gian
    @Query("SELECT COUNT(u) FROM UserEntity u WHERE u.createdAt BETWEEN :startDate AND :endDate")
    Long countByCreatedAtBetween(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);
    
    // Đếm users hoạt động
    long countByIsActiveTrue();
}
