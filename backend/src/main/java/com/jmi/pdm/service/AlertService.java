package com.jmi.pdm.service;

import com.jmi.pdm.domain.*;
import com.jmi.pdm.dto.Dtos.AlertDto;
import com.jmi.pdm.dto.Dtos.ResolveRequest;
import com.jmi.pdm.repository.jpa.AlertRepository;
import com.jmi.pdm.repository.jpa.MachineRepository;
import com.jmi.pdm.repository.jpa.MaintenanceLogRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class AlertService {

    private final AlertRepository alerts;
    private final MachineRepository machines;
    private final MaintenanceLogRepository logs;

    public AlertService(AlertRepository alerts, MachineRepository machines, MaintenanceLogRepository logs) {
        this.alerts = alerts;
        this.machines = machines;
        this.logs = logs;
    }

    @Transactional(readOnly = true)
    public List<AlertDto> list(AlertStatus status, boolean activeOnly, Long machineId, int limit) {
        PageRequest page = PageRequest.of(0, Math.max(1, Math.min(limit, 500)));
        List<Alert> result;
        if (machineId != null) {
            result = alerts.findByMachineIdOrderByCreatedAtDesc(machineId, page);
            if (status != null) {
                result = result.stream().filter(a -> a.getStatus() == status).toList();
            } else if (activeOnly) {
                result = result.stream().filter(a -> MonitoringService.UNRESOLVED.contains(a.getStatus())).toList();
            }
        } else if (activeOnly && status == null) {
            result = alerts.findByStatusInOrderByCreatedAtDesc(MonitoringService.UNRESOLVED, page);
        } else if (status != null) {
            result = alerts.findByStatusOrderByCreatedAtDesc(status, page);
        } else {
            result = alerts.findAllByOrderByCreatedAtDesc(page);
        }
        return result.stream().map(AlertDto::from).toList();
    }

    @Transactional
    public AlertDto acknowledge(Long id, String username) {
        Alert a = find(id);
        if (a.getStatus() == AlertStatus.RESOLVED) {
            throw new IllegalStateException("Alert " + id + " is already resolved");
        }
        if (a.getStatus() == AlertStatus.OPEN) {
            a.setStatus(AlertStatus.ACKNOWLEDGED);
            a.setAcknowledgedBy(username);
            a.setAcknowledgedAt(Instant.now());
            alerts.save(a);
        }
        return AlertDto.from(a);
    }

    /** Resolves the alert, writes the corresponding maintenance-log entry and returns the machine to service. */
    @Transactional
    public AlertDto resolve(Long id, String username, ResolveRequest req) {
        Alert a = find(id);
        String note = req != null && req.note() != null && !req.note().isBlank() ? req.note().trim() : null;
        Integer downtime = req != null ? req.downtimeMinutes() : null;
        markResolved(a, username, note);

        String description = "Predictive alert #" + a.getId() + " resolved"
                + (a.getPredictedModeName() != null ? " (" + a.getPredictedModeName() + ")" : "")
                + (note != null ? ": " + note : ".");
        logs.save(new MaintenanceLog(a.getMachine(), MaintenanceType.PREDICTIVE,
                truncate(description, 1000), downtime, a.getId(), username));

        recoverMachine(a.getMachine());
        return AlertDto.from(a);
    }

    /** Marks an alert resolved (idempotent). Used by resolve() and by manual maintenance logging. */
    @Transactional
    public void markResolved(Alert a, String username, String note) {
        if (a.getStatus() == AlertStatus.RESOLVED) {
            return;
        }
        a.setStatus(AlertStatus.RESOLVED);
        a.setResolvedBy(username);
        a.setResolvedAt(Instant.now());
        a.setResolutionNote(note);
        alerts.save(a);
    }

    /** Machine goes back to HEALTHY when no unresolved alerts remain. */
    @Transactional
    public void recoverMachine(Machine m) {
        long open = alerts.countByMachineIdAndStatusIn(m.getId(), MonitoringService.UNRESOLVED);
        if (open == 0) {
            m.setStatus(MachineStatus.HEALTHY);
            m.setHealthScore(100.0);
            machines.save(m);
        }
    }

    @Transactional(readOnly = true)
    public Alert find(Long id) {
        return alerts.findById(id).orElseThrow(() -> new NotFoundException("Alert " + id + " not found"));
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
