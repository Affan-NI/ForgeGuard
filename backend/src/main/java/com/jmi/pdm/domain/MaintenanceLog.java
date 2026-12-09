package com.jmi.pdm.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "maintenance_log")
public class MaintenanceLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "machine_id")
    private Machine machine;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaintenanceType type;

    @Column(nullable = false, length = 1000)
    private String description;

    private Integer downtimeMinutes;

    /** Optional link to the alert that triggered this work. */
    private Long alertId;

    @Column(nullable = false, length = 60)
    private String performedBy;

    @Column(nullable = false)
    private Instant performedAt = Instant.now();

    protected MaintenanceLog() { }

    public MaintenanceLog(Machine machine, MaintenanceType type, String description,
                          Integer downtimeMinutes, Long alertId, String performedBy) {
        this.machine = machine;
        this.type = type;
        this.description = description;
        this.downtimeMinutes = downtimeMinutes;
        this.alertId = alertId;
        this.performedBy = performedBy;
    }

    public Long getId() { return id; }
    public Machine getMachine() { return machine; }
    public MaintenanceType getType() { return type; }
    public String getDescription() { return description; }
    public Integer getDowntimeMinutes() { return downtimeMinutes; }
    public Long getAlertId() { return alertId; }
    public String getPerformedBy() { return performedBy; }
    public Instant getPerformedAt() { return performedAt; }
}
