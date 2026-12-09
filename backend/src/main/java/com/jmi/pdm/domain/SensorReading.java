package com.jmi.pdm.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

/**
 * Raw telemetry + the model's verdict, stored in MongoDB (high-frequency, schema-flexible data).
 * Machine metadata stays in MySQL; only the machine id/code is referenced here.
 */
@Document(collection = "sensor_readings")
@CompoundIndex(name = "machine_time", def = "{'machineId': 1, 'timestamp': -1}")
public class SensorReading {

    public static final String PREDICTION_OK = "OK";
    public static final String PREDICTION_UNAVAILABLE = "UNAVAILABLE";

    @Id
    private String id;

    private Long machineId;
    private String machineCode;
    private String type;
    private Instant timestamp;
    private String source;                 // API | SIMULATOR

    private double airTemperature;         // K
    private double processTemperature;     // K
    private double rotationalSpeed;        // rpm
    private double torque;                 // Nm
    private double toolWear;               // min

    // ---- model output (null until the prediction layer answered) ----
    private String predictionStatus;
    private Double failureProbability;
    private Boolean failurePredicted;
    private String predictedMode;
    private Map<String, Double> modeProbabilities;
    private String modelVersion;
    private Double mlLatencyMs;            // HTTP round-trip to the ML service
    private Double totalLatencyMs;         // ingestion -> alert/state update finished
    private boolean alertRaised;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Long getMachineId() { return machineId; }
    public void setMachineId(Long machineId) { this.machineId = machineId; }
    public String getMachineCode() { return machineCode; }
    public void setMachineCode(String machineCode) { this.machineCode = machineCode; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public double getAirTemperature() { return airTemperature; }
    public void setAirTemperature(double v) { this.airTemperature = v; }
    public double getProcessTemperature() { return processTemperature; }
    public void setProcessTemperature(double v) { this.processTemperature = v; }
    public double getRotationalSpeed() { return rotationalSpeed; }
    public void setRotationalSpeed(double v) { this.rotationalSpeed = v; }
    public double getTorque() { return torque; }
    public void setTorque(double v) { this.torque = v; }
    public double getToolWear() { return toolWear; }
    public void setToolWear(double v) { this.toolWear = v; }
    public String getPredictionStatus() { return predictionStatus; }
    public void setPredictionStatus(String s) { this.predictionStatus = s; }
    public Double getFailureProbability() { return failureProbability; }
    public void setFailureProbability(Double p) { this.failureProbability = p; }
    public Boolean getFailurePredicted() { return failurePredicted; }
    public void setFailurePredicted(Boolean b) { this.failurePredicted = b; }
    public String getPredictedMode() { return predictedMode; }
    public void setPredictedMode(String m) { this.predictedMode = m; }
    public Map<String, Double> getModeProbabilities() { return modeProbabilities; }
    public void setModeProbabilities(Map<String, Double> m) { this.modeProbabilities = m; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String v) { this.modelVersion = v; }
    public Double getMlLatencyMs() { return mlLatencyMs; }
    public void setMlLatencyMs(Double v) { this.mlLatencyMs = v; }
    public Double getTotalLatencyMs() { return totalLatencyMs; }
    public void setTotalLatencyMs(Double v) { this.totalLatencyMs = v; }
    public boolean isAlertRaised() { return alertRaised; }
    public void setAlertRaised(boolean alertRaised) { this.alertRaised = alertRaised; }
}
