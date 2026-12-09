package com.jmi.pdm.service;

import com.jmi.pdm.domain.Machine;
import com.jmi.pdm.dto.Dtos.MachineDto;
import com.jmi.pdm.dto.Dtos.MachineRequest;
import com.jmi.pdm.repository.jpa.AlertRepository;
import com.jmi.pdm.repository.jpa.MachineRepository;
import com.jmi.pdm.repository.jpa.MaintenanceLogRepository;
import com.jmi.pdm.repository.mongo.SensorReadingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MachineService {

    private final MachineRepository machines;
    private final AlertRepository alerts;
    private final MaintenanceLogRepository logs;
    private final SensorReadingRepository readings;

    public MachineService(MachineRepository machines, AlertRepository alerts,
                          MaintenanceLogRepository logs, SensorReadingRepository readings) {
        this.machines = machines;
        this.alerts = alerts;
        this.logs = logs;
        this.readings = readings;
    }

    @Transactional(readOnly = true)
    public List<MachineDto> list() {
        return machines.findAllByOrderByMachineCodeAsc().stream().map(MachineDto::from).toList();
    }

    @Transactional(readOnly = true)
    public MachineDto get(Long id) {
        return MachineDto.from(find(id));
    }

    @Transactional
    public MachineDto create(MachineRequest req) {
        String code = req.machineCode().trim();
        if (machines.existsByMachineCode(code)) {
            throw new IllegalStateException("Machine code '" + code + "' already exists");
        }
        Machine m = new Machine(code, req.name().trim(), req.type(), req.location(),
                Boolean.TRUE.equals(req.simulated()));
        return MachineDto.from(machines.save(m));
    }

    @Transactional
    public MachineDto update(Long id, MachineRequest req) {
        Machine m = find(id);
        String code = req.machineCode().trim();
        if (!code.equals(m.getMachineCode()) && machines.existsByMachineCode(code)) {
            throw new IllegalStateException("Machine code '" + code + "' already exists");
        }
        m.setMachineCode(code);
        m.setName(req.name().trim());
        m.setType(req.type());
        m.setLocation(req.location());
        if (req.simulated() != null) {
            m.setSimulated(req.simulated());
        }
        return MachineDto.from(machines.save(m));
    }

    /** Removes the machine with its alerts, maintenance history and raw telemetry. */
    @Transactional
    public void delete(Long id) {
        Machine m = find(id);
        alerts.deleteByMachineId(id);
        logs.deleteByMachineId(id);
        readings.deleteByMachineId(id);
        machines.delete(m);
    }

    Machine find(Long id) {
        return machines.findById(id).orElseThrow(() -> new NotFoundException("Machine " + id + " not found"));
    }
}
