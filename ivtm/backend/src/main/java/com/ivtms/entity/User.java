package com.ivtms.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import java.util.List;

@Entity
@Table(name = "users", indexes = {
    @Index(name = "idx_user_email", columnList = "email"),
    @Index(name = "idx_user_role", columnList = "role"),
    @Index(name = "idx_user_status", columnList = "status")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(min = 3, max = 100)
    @Column(name = "full_name")
    private String fullName;

    @NotBlank
    @Size(max = 255)
    @Column(name = "password")
    private String password;

    @NotBlank
    @Size(max = 100)
    @Email
    @Column(unique = true)
    private String email;

    @Column(unique = true)
    private String aadhaarNumber;

    @Column(nullable = false)
    private String role;

    @Builder.Default
    @Column(nullable = false)
    private String status = "Active";

    private String address;
    private String phone;

    @OneToMany(mappedBy = "owner", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Vehicle> vehicles;

    private String department;
    private java.time.LocalDateTime lastLoginAt;
    private java.time.LocalDateTime createdAt;

    public String getUsername() { return this.email; }
    public void setUsername(String username) { this.email = username; }
    public String getContactNumber() { return this.phone; }
    public void setContactNumber(String contactNumber) { this.phone = contactNumber; }
    public String getAccountStatus() { return this.status; }
    public void setAccountStatus(String accountStatus) { this.status = accountStatus; }
}
