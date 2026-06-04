package com.ivtms.repository;

import com.ivtms.entity.ComplianceCase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface ComplianceCaseRepository extends JpaRepository<ComplianceCase, Long> {
    Optional<ComplianceCase> findByVehicleRegistrationNumber(String regNo);
}
