package com.ivtms.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@EntityListeners(NotificationEntityListener.class)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    private String message;

    private String type; // e.g., INSURANCE_EXPIRY, PUC_EXPIRY

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type")
    private NotificationType notificationType; // INFO, WARNING, ALERT, SUCCESS

    private LocalDateTime createdAt;

    @Column(name = "is_read")
    private boolean isRead;

    @Column(name = "target_user_id")
    private Long targetUserId;

    @Column(name = "related_entity_id")
    private Long relatedEntityId;

    @Column(name = "related_entity_type")
    private String relatedEntityType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User recipient;

    // Custom builder to support delomboked .read() legacy calls
    public static class NotificationBuilder {
        public NotificationBuilder read(boolean read) {
            this.isRead = read;
            return this;
        }
    }

    // Support legacy boolean getter and setter names
    public boolean isRead() {
        return this.isRead;
    }

    public void setRead(boolean read) {
        this.isRead = read;
    }
}
