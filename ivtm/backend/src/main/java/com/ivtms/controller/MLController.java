package com.ivtms.controller;

import com.ivtms.dto.*;
import com.ivtms.entity.AQIReading;
import com.ivtms.entity.InsuranceClaim;
import com.ivtms.entity.PUCCertificate;
import com.ivtms.repository.AQIReadingRepository;
import com.ivtms.repository.InsuranceClaimRepository;
import com.ivtms.repository.PUCCertificateRepository;
import com.ivtms.service.MLService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/ml")
public class MLController {

    @Autowired
    private MLService mlService;

    @Autowired
    private InsuranceClaimRepository claimRepository;

    @Autowired
    private PUCCertificateRepository pucRepository;

    @Autowired
    private AQIReadingRepository aqiRepository;

    @PostMapping("/claim/predict")
    public ResponseEntity<FraudPredictionResponse> predictFraud(@RequestParam(required = false) Long claimId, @RequestBody FraudPredictionRequest request) {
        FraudPredictionResponse response = mlService.predictFraud(request);
        
        if (claimId != null) {
            claimRepository.findById(claimId).ifPresent(claim -> {
                claim.setFraudScore(response.getFraud_score());
                claim.setMlVerdict(response.getPrediction());
                claimRepository.save(claim);
            });
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/puc/predict")
    public ResponseEntity<PUCPredictionResponse> predictPUC(@RequestParam(required = false) Long pucId, @RequestBody PUCPredictionRequest request) {
        PUCPredictionResponse response = mlService.predictPUC(request);
        
        if (pucId != null) {
            pucRepository.findById(pucId).ifPresent(puc -> {
                puc.setRiskPrediction(response.getPrediction());
                pucRepository.save(puc);
            });
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/aqi/predict")
    public ResponseEntity<AQIPredictionResponse> predictAQI(@RequestParam(required = false) String location, @RequestBody AQIPredictionRequest request) {
        AQIPredictionResponse response = mlService.predictAQI(request);
        
        AQIReading aqiReading = AQIReading.builder()
                .location(location != null ? location : "Unknown")
                .timestamp(LocalDateTime.now())
                .pm25(request.getPm25())
                .pm10(request.getPm10())
                .temperature(request.getTemperature())
                .predictedAqi(response.getPrediction())
                .build();
        aqiRepository.save(aqiReading);
        
        return ResponseEntity.ok(response);
    }
}
