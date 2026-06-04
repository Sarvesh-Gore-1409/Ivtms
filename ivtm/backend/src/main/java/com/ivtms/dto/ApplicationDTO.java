package com.ivtms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplicationDTO {
    private Long id;
    private String appId;

    @NotBlank(message = "Full Name of Applicant is required.")
    @Size(min = 3, max = 100, message = "Full Name must be between 3 and 100 characters.")
    private String applicantName;

    private String type; // e.g. "New Registration"
    private String status; // e.g. "PENDING_REVIEW"
    private String rtoOffice;
    private LocalDateTime submittedAt;
    private String formattedSubmittedAt;
    private String remarks;
    private String rejectionReason;

    // Citizen Details
    @NotNull(message = "Linked Citizen Account is required.")
    private Long userId;

    @NotBlank(message = "Aadhaar Card Number is required.")
    @Pattern(regexp = "^\\d{12}$", message = "Aadhaar Card Number must be exactly 12 digits.")
    private String aadhaarNumber;

    @NotBlank(message = "Contact Phone Number is required.")
    @Pattern(regexp = "^\\d{10}$", message = "Contact Phone Number must be exactly 10 digits.")
    private String phoneNumber;

    @Email(message = "Invalid email format.")
    private String email; // From User

    @NotBlank(message = "Date of Birth is required.")
    private String dob;

    @NotBlank(message = "Gender selection is required.")
    private String gender;

    @NotBlank(message = "Permanent Address is required.")
    private String address;

    @NotBlank(message = "City is required.")
    private String city;

    @NotBlank(message = "State is required.")
    private String state;

    @NotBlank(message = "Pincode is required.")
    @Pattern(regexp = "^\\d{6}$", message = "Pincode must be exactly 6 digits.")
    private String pincode;

    @NotBlank(message = "Country is required.")
    private String country;

    // Vehicle Details
    private String vehicleType;

    @NotBlank(message = "Vehicle Category selection is required.")
    private String vehicleCategory; // Two Wheeler / Four Wheeler / Commercial / Heavy Vehicle

    @NotBlank(message = "Vehicle Model Name is required.")
    private String vehicleModel;

    @NotBlank(message = "Manufacturer Name is required.")
    private String manufacturer;

    @NotBlank(message = "Engine Number is required.")
    private String engineNumber;

    @NotBlank(message = "Chassis Number is required.")
    @Size(min = 17, max = 17, message = "Chassis Number must be exactly 17 characters.")
    private String chassisNumber;

    @NotBlank(message = "Manufacturing Year is required.")
    private String manufacturingYear;

    @NotBlank(message = "Fuel Type selection is required.")
    private String fuelType; // Petrol / Diesel / CNG / Electric / Hybrid

    @NotBlank(message = "Vehicle Color is required.")
    private String vehicleColor;

    private String registrationDate;
    private String insuranceStatus;
    private String insuranceExpiry;
    private String vehicleNumber;
    private String pucStatus;
    private String permitStatus;
    private String insuranceDetails;

    @NotNull(message = "Seating Capacity is required.")
    @Min(value = 1, message = "Seating Capacity must be at least 1.")
    private Integer seatingCapacity;

    // Document uploads bound directly from the Thymeleaf form
    private MultipartFile identityProof;
    private MultipartFile addressProof;
    private MultipartFile insuranceDoc;
    private MultipartFile pucDoc;
    private MultipartFile vehicleInvoice;

    // Document URLs populated after saving files
    private String identityProofUrl;
    private String addressProofUrl;
    private String vehicleInvoiceUrl;
    private String existingRcUrl;
    private String insuranceDocUrl;
    private String pucDocUrl;
    private String vehicleImageUrl;
    private String rcTransferDocUrl;

    private Integer fraudRiskScore;
    private String complianceStatus;
    private String requestedDocs;
    private Long parentApplicationId;
}
