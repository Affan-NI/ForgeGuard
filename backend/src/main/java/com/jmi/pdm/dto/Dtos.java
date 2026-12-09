package com.jmi.pdm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.jmi.pdm.domain.*;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.Map;

/** All request/response payloads. Entities are never serialised directly. */
public final class Dtos {

    private Dtos() { }

    // ------------------------------------------------------------------ auth
    public record LoginRequest(@NotBlank String username, @NotBlank String password) { }

    public record LoginResponse(String token, String tokenType, long expiresInSeconds,
                                String username, String fullName, Role role) { }

    // --------------------------------------------------------------- machines
    public record MachineRequest(
            @NotBlank @Size(max = 40) String machineCode,
            @NotBlank @Size(max = 120) String name,
            @NotNull MachineType type,
            @Size(max = 120) String location,
            Boolean simulated) { }

    public record MachineDto(Long id, String machineCode, String name, MachineType type, String location,
                             MachineStatus status, double healthScore, Double lastFailureProbability,
                             Instant lastReadingAt, boolean simulated) {
        public static MachineDto from(Machine m) {
            return new MachineDto(m.getId(), m.getMachineCode(), m.getName(), m.getType(), m.getLocation(),
                    m.getStatus(), Math.round(m.getHealthScore() * 10.0) / 10.0, m.getLastFailureProbability(),
                    m.getLastReadingAt(), m.isSimulated());
        }
    }

    // ---------------------------------------------------------------- sensors
    public record SensorReadingRequest(
            Long machineId,
            String machineCode,
            @Pattern(regexp = "[LMH]", message = "type must be L, M or H") String type,
            @NotNull @DecimalMin("250.0") @DecimalMax("350.0") Double airTemperature,
            @NotNull @DecimalMin("250.0") @DecimalMax("400.0") Double processTemperature,
            @NotNull @DecimalMin("1.0") @DecimalMax("10000.0") Double rotationalSpeed,
            @NotNull @DecimalMin("0.0") @DecimalMax("500.0") Double torque,
            @NotNull @DecimalMin("0.0") @DecimalMax("2000.0") Double toolWear,
            Instant timestamp) { }

    public record SensorReadingDto(String id, Long machineId, String machineCode, String type, Instant timestamp,
                                   String source, double airTemperature, double processTemperature,
                                   double rotationalSpeed, double torque, double toolWear,
                                   String predictionStatus, Double failureProbability, Boolean failurePredicted,
                                   String predictedMode, Map<String, Double> modeProbabilities, String modelVersion,
                                   Double mlLatencyMs, Double totalLatencyMs, boolean alertRaised) {
        public static SensorReadingDto from(SensorReading r) {
            return new SensorReadingDto(r.getId(), r.getMachineId(), r.getMachineCode(), r.getType(),
                    r.getTimestamp(), r.getSource(), r.getAirTemperature(), r.getProcessTemperature(),
                    r.getRotationalSpeed(), r.getTorque(), r.getToolWear(), r.getPredictionStatus(),
                    r.getFailureProbability(), r.getFailurePredicted(), r.getPredictedMode(),
                    r.getModeProbabilities(), r.getModelVersion(), r.getMlLatencyMs(), r.getTotalLatencyMs(),
                    r.isAlertRaised());
        }
    }

    public record IngestionResult(SensorReadingDto reading, MachineStatus machineStatus,
                                  boolean alertRaised, Long alertId) { }

    // ------------------------------------------------------- prediction (ML)
    /** Ad-hoc "what if" prediction, not tied to a machine and not persisted. */
    public record PredictRequest(
            @NotNull @Pattern(regexp = "[LMH]", message = "type must be L, M or H") String type,
            @NotNull @DecimalMin("250.0") @DecimalMax("350.0") Double airTemperature,
            @NotNull @DecimalMin("250.0") @DecimalMax("400.0") Double processTemperature,
            @NotNull @DecimalMin("1.0") @DecimalMax("10000.0") Double rotationalSpeed,
            @NotNull @DecimalMin("0.0") @DecimalMax("500.0") Double torque,
            @NotNull @DecimalMin("0.0") @DecimalMax("2000.0") Double toolWear) { }

    /** Wire format expected by the Python service (snake_case). */
    public record MlRequest(
            String type,
            @JsonProperty("air_temperature") double airTemperature,
            @JsonProperty("process_temperature") double processTemperature,
            @JsonProperty("rotational_speed") double rotationalSpeed,
            double torque,
            @JsonProperty("tool_wear") double toolWear) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MlPrediction(
            @JsonProperty("failure_probability") double failureProbability,
            @JsonProperty("failure_predicted") boolean failurePredicted,
            double threshold,
            @JsonProperty("failure_modes") Map<String, Double> failureModes,
            @JsonProperty("tool_change_advised") Boolean toolChangeAdvised,
            @JsonProperty("predicted_mode") String predictedMode,
            @JsonProperty("predicted_mode_name") String predictedModeName,
            @JsonProperty("model_name") String modelName,
            @JsonProperty("model_version") String modelVersion,
            @JsonProperty("inference_ms") double inferenceMs) { }

    // ----------------------------------------------------------------- alerts
    public record AlertDto(Long id, Long machineId, String machineCode, String machineName, Instant createdAt,
                           Instant lastSeenAt, double failureProbability, double peakProbability,
                           String predictedMode, String predictedModeName, AlertSeverity severity,
                           AlertStatus status, int occurrenceCount, String message, String acknowledgedBy,
                           Instant acknowledgedAt, String resolvedBy, Instant resolvedAt, String resolutionNote) {
        public static AlertDto from(Alert a) {
            Machine m = a.getMachine();
            return new AlertDto(a.getId(), m.getId(), m.getMachineCode(), m.getName(), a.getCreatedAt(),
                    a.getLastSeenAt(), a.getFailureProbability(), a.getPeakProbability(), a.getPredictedMode(),
                    a.getPredictedModeName(), a.getSeverity(), a.getStatus(), a.getOccurrenceCount(),
                    a.getMessage(), a.getAcknowledgedBy(), a.getAcknowledgedAt(), a.getResolvedBy(),
                    a.getResolvedAt(), a.getResolutionNote());
        }
    }

    public record ResolveRequest(@Size(max = 1000) String note, @PositiveOrZero Integer downtimeMinutes) { }

    // ------------------------------------------------------------ maintenance
    public record MaintenanceRequest(
            @NotNull Long machineId,
            @NotNull MaintenanceType type,
            @NotBlank @Size(max = 1000) String description,
            @PositiveOrZero Integer downtimeMinutes,
            Long alertId) { }

    public record MaintenanceDto(Long id, Long machineId, String machineCode, String machineName,
                                 MaintenanceType type, String description, Integer downtimeMinutes,
                                 Long alertId, String performedBy, Instant performedAt) {
        public static MaintenanceDto from(MaintenanceLog l) {
            Machine m = l.getMachine();
            return new MaintenanceDto(l.getId(), m.getId(), m.getMachineCode(), m.getName(), l.getType(),
                    l.getDescription(), l.getDowntimeMinutes(), l.getAlertId(), l.getPerformedBy(),
                    l.getPerformedAt());
        }
    }

    // ------------------------------------------------------------------ users
    public record UserRequest(
            @NotBlank @Size(min = 3, max = 60) String username,
            @NotBlank @Size(min = 8, max = 72) String password,
            @Size(max = 120) String fullName,
            @NotNull Role role) { }

    public record UserDto(Long id, String username, String fullName, Role role, boolean enabled) {
        public static UserDto from(AppUser u) {
            return new UserDto(u.getId(), u.getUsername(), u.getFullName(), u.getRole(), u.isEnabled());
        }
    }

    // -------------------------------------------------------------- dashboard
    public record LatencyStats(long samples, double avgMs, double p50Ms, double p95Ms, double maxMs,
                               double avgMlMs) { }

    public record DashboardSummary(long totalMachines, long healthy, long warning, long critical,
                                   long maintenance, long openAlerts, long readingsLastHour,
                                   double averageHealth, LatencyStats latency,
                                   boolean predictionServiceUp, String modelVersion) { }

    // -------------------------------------------------------------- simulator
    public record SimulatorStatus(boolean running, long intervalMs, double failureRate, int machines) { }

    public record InjectRequest(@NotNull Long machineId, @NotBlank String mode) { }
}
