package com.ivtms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PUCPredictionRequest {
    private Integer vehicle_age;
    private Double co_value;
    private Double hc_value;
}
