package com.jmi.pdm.service;

import com.jmi.pdm.config.PdmProperties;
import com.jmi.pdm.dto.Dtos.MlPrediction;
import com.jmi.pdm.dto.Dtos.MlRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;
import java.util.Optional;

/** HTTP client for the Python prediction microservice (Prediction Layer). Never throws: failures -> empty. */
@Component
public class PredictionClient {

    private static final Logger log = LoggerFactory.getLogger(PredictionClient.class);

    private final RestClient restClient;
    private volatile Instant lastSuccess;
    private volatile Instant lastFailure;
    private volatile String lastModelVersion;

    public PredictionClient(PdmProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(props.getMl().getConnectTimeoutMs());
        factory.setReadTimeout(props.getMl().getReadTimeoutMs());
        this.restClient = RestClient.builder()
                .baseUrl(props.getMl().getBaseUrl())
                .requestFactory(factory)
                .build();
    }

    public Optional<MlPrediction> predict(MlRequest request) {
        try {
            MlPrediction result = restClient.post()
                    .uri("/predict")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(MlPrediction.class);
            if (result == null) {
                markFailure("empty response");
                return Optional.empty();
            }
            lastSuccess = Instant.now();
            lastModelVersion = result.modelVersion();
            return Optional.of(result);
        } catch (RestClientException e) {
            markFailure(e.getMessage());
            return Optional.empty();
        }
    }

    private void markFailure(String reason) {
        lastFailure = Instant.now();
        log.warn("Prediction service call failed: {}", reason);
    }

    /** True when the most recent call succeeded (or nothing has failed yet since the last success). */
    public boolean isUp() {
        Instant ok = lastSuccess;
        Instant bad = lastFailure;
        if (ok == null) {
            return false;
        }
        return bad == null || ok.isAfter(bad);
    }

    public String getLastModelVersion() {
        return lastModelVersion;
    }

}
