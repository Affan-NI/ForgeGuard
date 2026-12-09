package com.jmi.pdm.service;

import com.jmi.pdm.domain.AlertStatus;
import com.jmi.pdm.domain.Machine;
import com.jmi.pdm.domain.MachineStatus;
import com.jmi.pdm.domain.SensorReading;
import com.jmi.pdm.dto.Dtos.DashboardSummary;
import com.jmi.pdm.dto.Dtos.LatencyStats;
import com.jmi.pdm.repository.jpa.AlertRepository;
import com.jmi.pdm.repository.jpa.MachineRepository;
import com.jmi.pdm.repository.mongo.SensorReadingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

@Service
public class DashboardService {

    private final MachineRepository machines;
    private final AlertRepository alerts;
    private final SensorReadingRepository readings;
    private final PredictionClient predictionClient;

    public DashboardService(MachineRepository machines, AlertRepository alerts,
                            SensorReadingRepository readings, PredictionClient predictionClient) {
        this.machines = machines;
        this.alerts = alerts;
        this.readings = readings;
        this.predictionClient = predictionClient;
    }

    @Transactional(readOnly = true)
    public DashboardSummary summary() {
        List<Machine> all = machines.findAll();
        double avgHealth = all.stream().mapToDouble(Machine::getHealthScore).average().orElse(100.0);
        long readingsLastHour = readings.countByTimestampAfter(Instant.now().minus(1, ChronoUnit.HOURS));
        return new DashboardSummary(
                all.size(),
                machines.countByStatus(MachineStatus.HEALTHY),
                machines.countByStatus(MachineStatus.WARNING),
                machines.countByStatus(MachineStatus.CRITICAL),
                machines.countByStatus(MachineStatus.MAINTENANCE),
                alerts.countByStatus(AlertStatus.OPEN) + alerts.countByStatus(AlertStatus.ACKNOWLEDGED),
                readingsLastHour,
                Math.round(avgHealth * 10.0) / 10.0,
                latencyStats(),
                predictionClient.isUp(),
                predictionClient.getLastModelVersion());
    }

    /** Ingestion -> alert latency over the most recent 200 successfully scored readings. */
    LatencyStats latencyStats() {
        List<SensorReading> recent = readings.findTop200ByTotalLatencyMsNotNullOrderByTimestampDesc();
        double[] total = recent.stream().mapToDouble(SensorReading::getTotalLatencyMs).sorted().toArray();
        if (total.length == 0) {
            return new LatencyStats(0, 0, 0, 0, 0, 0);
        }
        double avg = Arrays.stream(total).average().orElse(0);
        double avgMl = recent.stream().filter(r -> r.getMlLatencyMs() != null)
                .mapToDouble(SensorReading::getMlLatencyMs).average().orElse(0);
        return new LatencyStats(total.length, round(avg), round(percentile(total, 0.50)),
                round(percentile(total, 0.95)), round(total[total.length - 1]), round(avgMl));
    }

    /** Nearest-rank percentile on a sorted array. */
    static double percentile(double[] sorted, double q) {
        if (sorted.length == 0) {
            return 0;
        }
        int idx = (int) Math.ceil(q * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(idx, sorted.length - 1))];
    }

    private static double round(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
