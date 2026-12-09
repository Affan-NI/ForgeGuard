package com.jmi.pdm.service;

import com.jmi.pdm.domain.Alert;
import com.jmi.pdm.domain.Machine;
import com.jmi.pdm.domain.MaintenanceLog;
import com.jmi.pdm.dto.Dtos.MaintenanceDto;
import com.jmi.pdm.dto.Dtos.MaintenanceRequest;
import com.jmi.pdm.repository.jpa.MachineRepository;
import com.jmi.pdm.repository.jpa.MaintenanceLogRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MaintenanceService {

    private final MaintenanceLogRepository logs;
    private final MachineRepository machines;
    private final AlertService alertService;

    public MaintenanceService(MaintenanceLogRepository logs, MachineRepository machines, AlertService alertService) {
        this.logs = logs;
        this.machines = machines;
        this.alertService = alertService;
    }

    @Transactional(readOnly = true)
    public List<MaintenanceDto> list(Long machineId, int limit) {
        PageRequest page = PageRequest.of(0, Math.max(1, Math.min(limit, 500)));
        List<MaintenanceLog> result = machineId != null
                ? logs.findByMachineIdOrderByPerformedAtDesc(machineId, page)
                : logs.findAllByOrderByPerformedAtDesc(page);
        return result.stream().map(MaintenanceDto::from).toList();
    }

    /** Records completed work. If it references an alert, that alert is closed; the machine recovers if clean. */
    @Transactional
    public MaintenanceDto create(MaintenanceRequest req, String username) {
        Machine machine = machines.findById(req.machineId())
                .orElseThrow(() -> new NotFoundException("Machine " + req.machineId() + " not found"));

        if (req.alertId() != null) {
            Alert alert = alertService.find(req.alertId());
            if (!alert.getMachine().getId().equals(machine.getId())) {
                throw new IllegalArgumentException("Alert " + req.alertId() + " belongs to a different machine");
            }
            alertService.markResolved(alert, username, req.description());
        }

        MaintenanceLog log = logs.save(new MaintenanceLog(machine, req.type(), req.description().trim(),
                req.downtimeMinutes(), req.alertId(), username));
        alertService.recoverMachine(machine);
        return MaintenanceDto.from(log);
    }
}
