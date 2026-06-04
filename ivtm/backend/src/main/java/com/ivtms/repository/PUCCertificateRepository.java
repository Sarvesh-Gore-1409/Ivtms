package com.ivtms.repository;

import com.ivtms.entity.PUCCertificate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PUCCertificateRepository extends JpaRepository<PUCCertificate, Long> {
    Optional<PUCCertificate> findByCertificateNumber(String certificateNumber);
    List<PUCCertificate> findByVehicleId(Long vehicleId);
    Optional<PUCCertificate> findTopByVehicleIdOrderByTestDateDesc(Long vehicleId);
    List<PUCCertificate> findByExpiryDateBetweenAndStatus(java.time.LocalDate start, java.time.LocalDate end, String status);
    List<PUCCertificate> findByInspectorIdOrderByTestDateDesc(Long inspectorId);
    List<PUCCertificate> findByVehicle_RegistrationNumberContainingIgnoreCaseOrderByTestDateDesc(String rc);
    List<PUCCertificate> findByStatus(String status);
    long countByTestDate(java.time.LocalDate date);
    long countByResult(String result);
    long countByTestDateBetween(java.time.LocalDate start, java.time.LocalDate end);
    long countByStatus(String status);
    long countByExpiryDateBetween(java.time.LocalDate start, java.time.LocalDate end);

    @org.springframework.data.jpa.repository.Query("SELECT c FROM PUCCertificate c LEFT JOIN FETCH c.vehicle v LEFT JOIN FETCH v.owner WHERE " +
           "(:result IS NULL OR :result = '' OR LOWER(c.result) = LOWER(:result)) AND " +
           "(:status IS NULL OR :status = '' OR LOWER(c.status) = LOWER(:status)) AND " +
           "(:fromDate IS NULL OR c.expiryDate >= :fromDate) AND " +
           "(:toDate IS NULL OR c.expiryDate <= :toDate)")
    List<PUCCertificate> searchCertificatesWithVehicleAndOwner(
            @org.springframework.data.repository.query.Param("result") String result,
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("fromDate") java.time.LocalDate fromDate,
            @org.springframework.data.repository.query.Param("toDate") java.time.LocalDate toDate);

    @org.springframework.data.jpa.repository.Query("SELECT c FROM PUCCertificate c LEFT JOIN FETCH c.vehicle v WHERE c.vehicle.id IN :vehicleIds")
    List<PUCCertificate> findByVehicleIdIn(@org.springframework.data.repository.query.Param("vehicleIds") List<Long> vehicleIds);
}
