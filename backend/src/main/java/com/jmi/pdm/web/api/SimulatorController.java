package com.jmi.pdm.web.api;

import com.jmi.pdm.dto.Dtos.IngestionResult;
import com.jmi.pdm.dto.Dtos.InjectRequest;
import com.jmi.pdm.dto.Dtos.SimulatorStatus;
import com.jmi.pdm.service.SimulatorService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/simulator")
public class SimulatorController {

    private final SimulatorService simulator;

    public SimulatorController(SimulatorService simulator) {
        this.simulator = simulator;
    }

    @GetMapping
    public SimulatorStatus status() {
        return simulator.status();
    }

    @PostMapping("/start")
    public SimulatorStatus start() {
        simulator.start();
        return simulator.status();
    }

    @PostMapping("/stop")
    public SimulatorStatus stop() {
        simulator.stop();
        return simulator.status();
    }

    /** Demo aid: inject a reading that violates TWF/HDF/PWF/OSF limits on one machine. */
    @PostMapping("/inject")
    public IngestionResult inject(@Valid @RequestBody InjectRequest req) {
        return simulator.inject(req.machineId(), req.mode());
    }
}
