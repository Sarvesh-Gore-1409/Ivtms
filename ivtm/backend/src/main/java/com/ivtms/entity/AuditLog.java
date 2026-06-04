package com.ivtms.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_email")
    private String userEmail;

    @Column(name = "performed_by")
    private String performedBy;

    private String action;
    private String resource;
    private String status; // SUCCESS, FAILED, WARNING
    private String ipAddress;
    private String details;

    @Column(name = "timestamp")
    private LocalDateTime timestamp;

    private Long entityId;
    private String oldValue;
    private String newValue;
    private String deviceInfo;

    public String getPerformedByUser() {
        return this.performedBy != null ? this.performedBy : this.userEmail;
    }

    @PrePersist
    protected void onCreate() {
        timestamp = LocalDateTime.now();
    }
}
