package com.jmi.pdm.web.api;

import com.jmi.pdm.dto.Dtos.MaintenanceDto;
import com.jmi.pdm.dto.Dtos.MaintenanceRequest;
import com.jmi.pdm.service.MaintenanceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/maintenance")
public class MaintenanceController {

    private final MaintenanceService service;

    public MaintenanceController(MaintenanceService service) {
        this.service = service;
    }

    @GetMapping
    public List<MaintenanceDto> list(@RequestParam(required = false) Long machineId,
                                     @RequestParam(defaultValue = "100") int limit) {
        return service.list(machineId, limit);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MaintenanceDto create(@Valid @RequestBody MaintenanceRequest req, Authentication auth) {
        return service.create(req, auth.getName());
    }
}
