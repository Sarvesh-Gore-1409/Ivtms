package com.ivtms.service;

import com.ivtms.dto.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class MLService {

    private final RestTemplate restTemplate;

    @Value("${app.ml-service.base-url:http://localhost:5000}")
    private String mlServiceBaseUrl;

    public MLService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public FraudPredictionResponse predictFraud(FraudPredictionRequest request) {
        String url = mlServiceBaseUrl + "/predict/fraud";
        return restTemplate.postForObject(url, request, FraudPredictionResponse.class);
    }

    public PUCPredictionResponse predictPUC(PUCPredictionRequest request) {
        String url = mlServiceBaseUrl + "/predict/puc";
        return restTemplate.postForObject(url, request, PUCPredictionResponse.class);
    }

    public AQIPredictionResponse predictAQI(AQIPredictionRequest request) {
        String url = mlServiceBaseUrl + "/predict/aqi";
        return restTemplate.postForObject(url, request, AQIPredictionResponse.class);
    }
}
