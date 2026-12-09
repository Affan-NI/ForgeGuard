package com.jmi.pdm.web.api;

import com.jmi.pdm.dto.Dtos.MlPrediction;
import com.jmi.pdm.dto.Dtos.MlRequest;
import com.jmi.pdm.dto.Dtos.PredictRequest;
import com.jmi.pdm.service.PredictionClient;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/predict")
public class PredictController {

    private final PredictionClient client;

    public PredictController(PredictionClient client) {
        this.client = client;
    }

    /** "What-if" scoring of a feature vector. Nothing is stored and no alert is raised. */
    @PostMapping
    public MlPrediction predict(@Valid @RequestBody PredictRequest req) {
        return client.predict(new MlRequest(req.type(), req.airTemperature(), req.processTemperature(),
                        req.rotationalSpeed(), req.torque(), req.toolWear()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Prediction service is unavailable"));
    }
}
