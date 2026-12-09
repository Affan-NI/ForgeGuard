package com.jmi.pdm.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "alert", indexes = {
        @Index(name = "idx_alert_status", columnList = "status"),
        @Index(name = "idx_alert_machine", columnList = "machine_id")
})
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "machine_id")
    private Machine machine;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    private Instant lastSeenAt = Instant.now();

    @Column(nullable = false)
    private double failureProbability;

    @Column(nullable = false)
    private double peakProbability;

    /** TWF / HDF / PWF / OSF / UNSPECIFIED */
    @Column(length = 20)
    private String predictedMode;

    @Column(length = 60)
    private String predictedModeName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AlertSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AlertStatus status = AlertStatus.OPEN;

    /** How many consecutive over-threshold readings were folded into this alert. */
    @Column(nullable = false)
    private int occurrenceCount = 1;

    @Column(length = 24)
    private String sensorReadingId;

    @Column(length = 500)
    private String message;

    @Column(length = 60)
    private String acknowledgedBy;
    private Instant acknowledgedAt;

    @Column(length = 60)
    private String resolvedBy;
    private Instant resolvedAt;

    @Column(length = 1000)
    private String resolutionNote;

    protected Alert() { }

    public Alert(Machine machine, double probability, String mode, String modeName,
                 AlertSeverity severity, String sensorReadingId, String message) {
        this.machine = machine;
        this.failureProbability = probability;
        this.peakProbability = probability;
        this.predictedMode = mode;
        this.predictedModeName = modeName;
        this.severity = severity;
        this.sensorReadingId = sensorReadingId;
        this.message = message;
    }

    public Long getId() { return id; }
    public Machine getMachine() { return machine; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public double getFailureProbability() { return failureProbability; }
    public double getPeakProbability() { return peakProbability; }
    public String getPredictedMode() { return predictedMode; }
    public String getPredictedModeName() { return predictedModeName; }
    public AlertSeverity getSeverity() { return severity; }
    public AlertStatus getStatus() { return status; }
    public int getOccurrenceCount() { return occurrenceCount; }
    public String getSensorReadingId() { return sensorReadingId; }
    public String getMessage() { return message; }
    public String getAcknowledgedBy() { return acknowledgedBy; }
    public Instant getAcknowledgedAt() { return acknowledgedAt; }
    public String getResolvedBy() { return resolvedBy; }
    public Instant getResolvedAt() { return resolvedAt; }
    public String getResolutionNote() { return resolutionNote; }

    public void setLastSeenAt(Instant t) { this.lastSeenAt = t; }
    public void setFailureProbability(double p) { this.failureProbability = p; }
    public void setPeakProbability(double p) { this.peakProbability = p; }
    public void setPredictedMode(String m) { this.predictedMode = m; }
    public void setPredictedModeName(String n) { this.predictedModeName = n; }
    public void setSeverity(AlertSeverity s) { this.severity = s; }
    public void setStatus(AlertStatus s) { this.status = s; }
    public void setOccurrenceCount(int c) { this.occurrenceCount = c; }
    public void setMessage(String m) { this.message = m; }
    public void setAcknowledgedBy(String u) { this.acknowledgedBy = u; }
    public void setAcknowledgedAt(Instant t) { this.acknowledgedAt = t; }
    public void setResolvedBy(String u) { this.resolvedBy = u; }
    public void setResolvedAt(Instant t) { this.resolvedAt = t; }
    public void setResolutionNote(String n) { this.resolutionNote = n; }
}
