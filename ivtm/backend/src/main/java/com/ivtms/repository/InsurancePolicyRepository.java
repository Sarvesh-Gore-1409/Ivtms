package com.ivtms.repository;

import com.ivtms.entity.InsurancePolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InsurancePolicyRepository extends JpaRepository<InsurancePolicy, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<InsurancePolicy> {
    Optional<InsurancePolicy> findByPolicyNumber(String policyNumber);
    List<InsurancePolicy> findByVehicleId(Long vehicleId);
    List<InsurancePolicy> findByStatus(String status);
    List<InsurancePolicy> findByVehicle_Owner_EmailIgnoreCase(String email);
    List<InsurancePolicy> findByExpiryDateBetweenAndStatus(java.time.LocalDate start, java.time.LocalDate end, String status);

    @org.springframework.data.jpa.repository.Query("SELECT p FROM InsurancePolicy p LEFT JOIN FETCH p.vehicle v LEFT JOIN FETCH v.owner WHERE " +
           "(:status IS NULL OR :status = '' OR p.status = :status) AND " +
           "(:search IS NULL OR :search = '' OR LOWER(p.policyNumber) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(v.owner.fullName) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(v.registrationNumber) LIKE LOWER(CONCAT('%', :search, '%')))")
    List<InsurancePolicy> searchPoliciesWithVehicleAndOwner(
            @org.springframework.data.repository.query.Param("status") String status, 
            @org.springframework.data.repository.query.Param("search") String search);

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(p) FROM InsurancePolicy p WHERE p.status = 'PENDING' OR p.status = 'PENDING_VERIFICATION'")
    long countPendingInsurances();

    @org.springframework.data.jpa.repository.Query("SELECT p FROM InsurancePolicy p LEFT JOIN FETCH p.vehicle v WHERE p.vehicle.id IN :vehicleIds")
    List<InsurancePolicy> findByVehicleIdIn(@org.springframework.data.repository.query.Param("vehicleIds") List<Long> vehicleIds);
}
