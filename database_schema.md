# IVTMS Database Schema

This document outlines the database tables and entity relationships for the Intelligent Vehicle Traffic Management System (IVTMS).

## Entity-Relationship Diagram

```mermaid
erDiagram
    User ||--o{ Vehicle : "owns"
    Vehicle ||--o{ InsurancePolicy : "has"
    Vehicle ||--o{ PUCCertificate : "has"
    Vehicle ||--o{ TaxRecord : "has"
    Vehicle ||--o{ Permit : "has"
    Vehicle ||--o{ FraudCase : "involved in"
    InsurancePolicy ||--o{ InsuranceClaim : "has claims"
    User ||--o{ Notification : "receives"
    User ||--o{ PUCAppointment : "books"
    Vehicle ||--o{ PUCAppointment : "for"
    User ||--o{ Document : "uploads"
    User ||--o{ Application : "submits"

    User {
        Long id PK
        String full_name
        String password
        String email
        String aadhaarNumber
        String role
        String status
        String address
        String phone
    }

    Vehicle {
        Long id PK
        String registrationNumber
        String manufacturer
        String model
        Integer manufacturingYear
        String engineNumber
        String chassisNumber
        String fuelType
        String status
        Long user_id FK
    }

    InsurancePolicy {
        Long id PK
        String policyNumber
        String provider
        Date startDate
        Date endDate
        String status
        Long vehicle_id FK
    }
    
    InsuranceClaim {
        Long id PK
        String claimNumber
        Date claimDate
        Double amount
        String status
        Long policy_id FK
    }

    PUCCertificate {
        Long id PK
        String certificateNumber
        Date issueDate
        Date expiryDate
        String status
        Long vehicle_id FK
    }

    TaxRecord {
        Long id PK
        String receiptNumber
        Double amountPaid
        Date paymentDate
        Date validUntil
        String status
        Long vehicle_id FK
    }

    Permit {
        Long id PK
        String permitNumber
        String permitType
        Date issueDate
        Date expiryDate
        String status
        Long vehicle_id FK
    }

    Document {
        Long id PK
        String documentType
        String filePath
        Date uploadDate
        String status
        Long user_id FK
    }

    FraudCase {
        Long id PK
        String caseNumber
        String description
        Date reportDate
        String status
        Long vehicle_id FK
    }

    Notification {
        Long id PK
        String title
        String message
        Date createdAt
        Boolean isRead
        Long user_id FK
    }

    PUCAppointment {
        Long id PK
        Date appointmentDate
        String centerLocation
        String status
        Long user_id FK
        Long vehicle_id FK
    }

    SystemSetting {
        Long id PK
        String settingKey
        String settingValue
        String description
    }

    AQIReading {
        Long id PK
        String location
        Double aqiValue
        Date readingDate
    }

    AuditLog {
        Long id PK
        String action
        String performedBy
        Date timestamp
        String details
    }
    
    Application {
        Long id PK
        String applicationType
        Date submissionDate
        String status
        Long user_id FK
    }
```

## Table Descriptions

### Core Entities
*   **users**: Stores all user accounts (Citizens, RTO Admins, PUC Centers, Insurance Agents) with their roles, credentials, and profile details.
*   **vehicles**: Stores all registered vehicles, linked to their owners via `user_id`. Tracks compliance status, engine details, and fuel type.

### Compliance & Records
*   **insurance_policies**: Records active and expired insurance policies for vehicles.
*   **insurance_claims**: Tracks insurance claims made against policies.
*   **puc_certificates**: Stores Pollution Under Control (PUC) certificates issued to vehicles.
*   **tax_records**: Logs road tax payments and their validity periods.
*   **permits**: Stores commercial or special permits issued to vehicles.

### Operations & Services
*   **documents**: Central table for all uploaded documents (Aadhaar, Registration, etc.) by users.
*   **puc_appointments**: Bookings made by users for PUC testing at authorized centers.
*   **applications**: Tracks various applications submitted by users (e.g., new registration, transfer of ownership).
*   **notifications**: System-generated alerts and messages sent to users.
*   **fraud_cases**: Logs flagged suspicious activities or violations associated with vehicles.

### System & Telemetry
*   **system_settings**: Key-value pairs for global application configuration.
*   **aqi_readings**: Environmental data for real-time Air Quality Index monitoring in different locations.
*   **audit_logs**: Security and compliance logs tracking who performed what action and when.
