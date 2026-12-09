package com.jmi.pdm.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "machine")
public class Machine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String machineCode;

    @Column(nullable = false, length = 120)
    private String name;

    /** Product quality variant processed by the machine (L/M/H) - an input feature of the model. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 1)
    private MachineType type;

    @Column(length = 120)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MachineStatus status = MachineStatus.HEALTHY;

    /** 0-100, exponentially smoothed (1 - failure probability). */
    @Column(nullable = false)
    private double healthScore = 100.0;

    private Double lastFailureProbability;

    private Instant lastReadingAt;

    /** true = readings are produced by the built-in dataset simulator. */
    @Column(nullable = false)
    private boolean simulated = false;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Machine() { }

    public Machine(String machineCode, String name, MachineType type, String location, boolean simulated) {
        this.machineCode = machineCode;
        this.name = name;
        this.type = type;
        this.location = location;
        this.simulated = simulated;
    }

    public Long getId() { return id; }
    public String getMachineCode() { return machineCode; }
    public String getName() { return name; }
    public MachineType getType() { return type; }
    public String getLocation() { return location; }
    public MachineStatus getStatus() { return status; }
    public double getHealthScore() { return healthScore; }
    public Double getLastFailureProbability() { return lastFailureProbability; }
    public Instant getLastReadingAt() { return lastReadingAt; }
    public boolean isSimulated() { return simulated; }
    public Instant getCreatedAt() { return createdAt; }

    public void setMachineCode(String machineCode) { this.machineCode = machineCode; }
    public void setName(String name) { this.name = name; }
    public void setType(MachineType type) { this.type = type; }
    public void setLocation(String location) { this.location = location; }
    public void setStatus(MachineStatus status) { this.status = status; }
    public void setHealthScore(double healthScore) { this.healthScore = healthScore; }
    public void setLastFailureProbability(Double p) { this.lastFailureProbability = p; }
    public void setLastReadingAt(Instant t) { this.lastReadingAt = t; }
    public void setSimulated(boolean simulated) { this.simulated = simulated; }
}
