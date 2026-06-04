package com.ivtms.repository;

import com.ivtms.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientIdOrderByCreatedAtDesc(Long recipientId);
    
    @Query("SELECT COUNT(n) FROM Notification n WHERE n.recipient.id = :recipientId AND n.isRead = :isRead")
    long countByRecipientIdAndRead(@Param("recipientId") Long recipientId, @Param("isRead") boolean isRead);
    
    List<Notification> findByRecipientEmailIgnoreCase(String email);
    
    @Query("SELECT COUNT(n) FROM Notification n WHERE LOWER(n.recipient.email) = LOWER(:email) AND n.isRead = :isRead")
    long countByRecipientEmailIgnoreCaseAndRead(@Param("email") String email, @Param("isRead") boolean isRead);

    @Query("SELECT n FROM Notification n WHERE n.targetUserId = :targetUserId AND n.isRead = false ORDER BY n.createdAt DESC")
    List<Notification> findByTargetUserIdAndIsReadFalseOrderByCreatedAtDesc(@Param("targetUserId") Long targetUserId);

    List<Notification> findByTargetUserIdOrderByCreatedAtDesc(Long targetUserId);

    long countByTargetUserIdAndIsReadFalse(Long targetUserId);
}
