package com.ivtms.repository;

import com.ivtms.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<AuditLog> {
    List<AuditLog> findAllByOrderByTimestampDesc();
    List<AuditLog> findTop10ByOrderByTimestampDesc();
    List<AuditLog> findByActionOrderByTimestampDesc(String action);
    Page<AuditLog> findByActionContainingAndPerformedByContaining(String action, String performedBy, Pageable pageable);
    Page<AuditLog> findByActionContaining(String action, Pageable pageable);
    Page<AuditLog> findByPerformedByContaining(String performedBy, Pageable pageable);
}
