package com.ivtms.repository;

import com.ivtms.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientIdOrderByCreatedAtDesc(Long recipientId);
    long countByRecipientIdAndRead(Long recipientId, boolean read);
    List<Notification> findByRecipientEmailIgnoreCase(String email);
    long countByRecipientEmailIgnoreCaseAndRead(String email, boolean read);
}
