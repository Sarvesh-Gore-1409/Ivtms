package com.ivtms.repository;

import com.ivtms.entity.FraudCase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FraudCaseRepository extends JpaRepository<FraudCase, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<FraudCase> {
    List<FraudCase> findByStatus(String status);
    long countByStatus(String status);
    long countBySeverity(String severity);
    List<FraudCase> findAllByOrderByReportedDateDesc();
    List<FraudCase> findByVehicleNo(String vehicleNo);
    boolean existsByVehicleNoAndDetails(String vehicleNo, String details);

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(f) FROM FraudCase f WHERE f.status = :status AND f.reportedDate BETWEEN :from AND :to")
    long countByStatusAndReportedDateBetween(@org.springframework.data.repository.query.Param("status") String status, @org.springframework.data.repository.query.Param("from") java.time.LocalDateTime from, @org.springframework.data.repository.query.Param("to") java.time.LocalDateTime to);
}
