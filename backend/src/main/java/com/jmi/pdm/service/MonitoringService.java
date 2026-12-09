package com.jmi.pdm.service;

import com.jmi.pdm.domain.*;
import com.jmi.pdm.dto.Dtos.MlPrediction;
import com.jmi.pdm.repository.jpa.AlertRepository;
import com.jmi.pdm.repository.jpa.MachineRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Applies a model verdict to the relational state (machine health + alerts) in ONE transaction. */
@Service
public class MonitoringService {

    /** Weight of the newest reading in the smoothed health score. */
    static final double HEALTH_ALPHA = 0.3;
    static final List<AlertStatus> UNRESOLVED = List.of(AlertStatus.OPEN, AlertStatus.ACKNOWLEDGED);

    private final MachineRepository machines;
    private final AlertRepository alerts;

    public MonitoringService(MachineRepository machines, AlertRepository alerts) {
        this.machines = machines;
        this.alerts = alerts;
    }

    public record Outcome(MachineStatus status, boolean alertRaised, Long alertId) { }

    @Transactional
    public Outcome applyPrediction(Long machineId, MlPrediction pred, String readingId,
                                   AlertPolicy policy, Instant at) {
        Machine m = machines.findById(machineId)
                .orElseThrow(() -> new NotFoundException("Machine " + machineId + " not found"));
        double p = pred.failureProbability();

        m.setLastFailureProbability(p);
        m.setLastReadingAt(at);
        double instant = 100.0 * (1.0 - p);
        double smoothed = (1 - HEALTH_ALPHA) * m.getHealthScore() + HEALTH_ALPHA * instant;
        m.setHealthScore(Math.max(0.0, Math.min(100.0, smoothed)));

        boolean raised = false;
        Long alertId = null;

        // A machine that is under maintenance keeps its state and never raises alerts.
        if (m.getStatus() != MachineStatus.MAINTENANCE) {
            m.setStatus(policy.statusFor(p));
            // Tool-wear failures are random inside the 200-240 min window and cannot be predicted from the
            // sensors, but they can be prevented: advise a tool change instead of waiting for the failure.
            if (m.getStatus() == MachineStatus.HEALTHY && Boolean.TRUE.equals(pred.toolChangeAdvised())) {
                m.setStatus(MachineStatus.WARNING);
            }
            if (policy.shouldAlert(p)) {
                Optional<Alert> existing = alerts.findFirstByMachineIdAndStatusInOrderByCreatedAtDesc(machineId, UNRESOLVED);
                if (existing.isPresent()) {
                    fold(existing.get(), pred, policy, at);
                    alertId = existing.get().getId();
                } else {
                    Alert a = new Alert(m, p, pred.predictedMode(), pred.predictedModeName(),
                            policy.severityFor(p), readingId, describe(m, pred));
                    a = alerts.save(a);
                    raised = true;
                    alertId = a.getId();
                }
            }
        }
        machines.save(m);
        return new Outcome(m.getStatus(), raised, alertId);
    }

    /** Reading stored but the model could not be reached: only record that the machine is alive. */
    @Transactional
    public void touch(Long machineId, Instant at) {
        machines.findById(machineId).ifPresent(m -> {
            m.setLastReadingAt(at);
            machines.save(m);
        });
    }

    /** Repeated over-threshold readings update the open alert instead of flooding the operators. */
    private void fold(Alert a, MlPrediction pred, AlertPolicy policy, Instant at) {
        double p = pred.failureProbability();
        a.setOccurrenceCount(a.getOccurrenceCount() + 1);
        a.setLastSeenAt(at);
        a.setFailureProbability(p);
        if (p > a.getPeakProbability()) {
            a.setPeakProbability(p);
            if (policy.severityFor(p) == AlertSeverity.CRITICAL) {
                a.setSeverity(AlertSeverity.CRITICAL);
            }
        }
        boolean currentVague = a.getPredictedMode() == null || "UNSPECIFIED".equals(a.getPredictedMode());
        if (currentVague && pred.predictedMode() != null && !"UNSPECIFIED".equals(pred.predictedMode())) {
            a.setPredictedMode(pred.predictedMode());
            a.setPredictedModeName(pred.predictedModeName());
        }
        alerts.save(a);
    }

    private static String describe(Machine m, MlPrediction pred) {
        String mode = pred.predictedModeName() != null ? pred.predictedModeName() : "failure";
        return String.format("%s (%s): %.0f%% failure risk - likely %s. Inspect before next shift.",
                m.getName(), m.getMachineCode(), pred.failureProbability() * 100.0, mode.toLowerCase());
    }
}
