package com.ivtms.repository;

import com.ivtms.entity.Application;
import com.ivtms.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationRepository extends JpaRepository<Application, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Application> {
    Optional<Application> findByAppId(String appId);
    List<Application> findByStatus(String status);
    List<Application> findByStatusIn(List<String> statuses);
    List<Application> findByUser(User user);
    long countByStatus(String status);
    List<Application> findByStatusOrderBySubmittedAtDesc(String status);

    @org.springframework.data.jpa.repository.Query("SELECT a FROM Application a LEFT JOIN FETCH a.user WHERE a.identityProofUrl = :url OR a.addressProofUrl = :url OR a.vehicleInvoiceUrl = :url OR a.existingRcUrl = :url OR a.insuranceDocUrl = :url OR a.pucDocUrl = :url OR a.vehicleImageUrl = :url")
    Optional<Application> findByAnyDocumentUrl(@org.springframework.data.repository.query.Param("url") String url);

    @org.springframework.data.jpa.repository.Query("SELECT a FROM Application a WHERE LOWER(a.applicantName) LIKE LOWER(CONCAT('%', :ownerName, '%')) OR LOWER(a.appId) LIKE LOWER(CONCAT('%', :appId, '%'))")
    List<Application> findByOwnerNameContainingIgnoreCaseOrAppIdContainingIgnoreCase(@org.springframework.data.repository.query.Param("ownerName") String ownerName, @org.springframework.data.repository.query.Param("appId") String appId);

    @org.springframework.data.jpa.repository.Query("SELECT COUNT(a) FROM Application a WHERE a.status = :status AND a.submittedAt BETWEEN :from AND :to")
    long countByStatusAndSubmittedAtBetween(@org.springframework.data.repository.query.Param("status") String status, @org.springframework.data.repository.query.Param("from") java.time.LocalDateTime from, @org.springframework.data.repository.query.Param("to") java.time.LocalDateTime to);
}
