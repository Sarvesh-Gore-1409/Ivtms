package com.ivtms.repository;

import com.ivtms.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Vehicle> {
    List<Vehicle> findByOwnerId(Long ownerId);
    List<Vehicle> findByOwnerEmailIgnoreCase(String email);
    Optional<Vehicle> findByRegistrationNumber(String registrationNumber);
    Boolean existsByRegistrationNumber(String registrationNumber);
    List<Vehicle> findByChassisNumber(String chassisNumber);

    @org.springframework.data.jpa.repository.Query("SELECT v FROM Vehicle v WHERE " +
           "(:reg IS NULL OR :reg = '' OR LOWER(v.registrationNumber) LIKE LOWER(CONCAT('%', :reg, '%'))) AND " +
           "(:chassis IS NULL OR :chassis = '' OR LOWER(v.chassisNumber) LIKE LOWER(CONCAT('%', :chassis, '%'))) AND " +
           "(:owner IS NULL OR :owner = '' OR LOWER(v.owner.fullName) LIKE LOWER(CONCAT('%', :owner, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR LOWER(v.status) = LOWER(:status))")
    List<Vehicle> searchVehicles(
            @org.springframework.data.repository.query.Param("reg") String reg,
            @org.springframework.data.repository.query.Param("chassis") String chassis,
            @org.springframework.data.repository.query.Param("owner") String owner,
            @org.springframework.data.repository.query.Param("status") String status
    );

    @org.springframework.data.jpa.repository.Query("SELECT v FROM Vehicle v WHERE LOWER(v.registrationNumber) LIKE LOWER(CONCAT('%', :reg, '%')) OR LOWER(v.owner.fullName) LIKE LOWER(CONCAT('%', :ownerName, '%'))")
    List<Vehicle> findByRegistrationNumberContainingIgnoreCaseOrOwnerNameContainingIgnoreCase(@org.springframework.data.repository.query.Param("reg") String reg, @org.springframework.data.repository.query.Param("ownerName") String ownerName);

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(v) FROM Vehicle v WHERE v.operationalStatus = 'ACTIVE' OR v.operationalStatus IS NULL")
    long countActiveVehicles();

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(v) FROM Vehicle v WHERE v.operationalStatus = 'SUSPENDED'")
    long countSuspendedVehicles();

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(v) FROM Vehicle v WHERE " +
           "EXISTS (SELECT ip FROM InsurancePolicy ip WHERE ip.vehicle = v AND ip.expiryDate < :today) OR " +
           "EXISTS (SELECT puc FROM PUCCertificate puc WHERE puc.vehicle = v AND puc.expiryDate < :today)")
    long countVehiclesWithExpiredDocs(@org.springframework.data.repository.query.Param("today") java.time.LocalDate today);
}
