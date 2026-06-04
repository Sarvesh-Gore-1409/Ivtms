package com.ivtms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudPredictionRequest {
    private Double claim_amount;
    private Integer vehicle_age;
    private Integer number_of_claims;
    private Integer policy_duration;
}
