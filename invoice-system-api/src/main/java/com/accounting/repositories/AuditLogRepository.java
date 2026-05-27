package com.accounting.repositories;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import com.accounting.entities.AuditLogEntity;

@Repository
public interface AuditLogRepository extends MongoRepository<AuditLogEntity, String> {
    List<AuditLogEntity> findByUserId(Long userId);

    List<AuditLogEntity> findByUserIdOrderByTimestampDesc(Long userId);

    List<AuditLogEntity> findByUserIdAndTimestampBetween(Long userId, LocalDateTime start, LocalDateTime end);

    List<AuditLogEntity> findByAction(String action);

    List<AuditLogEntity> findByTimestampBetween(LocalDateTime start, LocalDateTime end);

    List<AuditLogEntity> findByTimestampBetweenOrderByTimestampDesc(LocalDateTime start, LocalDateTime end);
}
