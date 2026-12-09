package com.jmi.pdm.web.api;

import com.jmi.pdm.domain.AlertStatus;
import com.jmi.pdm.dto.Dtos.AlertDto;
import com.jmi.pdm.dto.Dtos.ResolveRequest;
import com.jmi.pdm.service.AlertService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService service;

    public AlertController(AlertService service) {
        this.service = service;
    }

    /** status=OPEN|ACKNOWLEDGED|RESOLVED, or active=true for OPEN+ACKNOWLEDGED. */
    @GetMapping
    public List<AlertDto> list(@RequestParam(required = false) AlertStatus status,
                               @RequestParam(defaultValue = "false") boolean active,
                               @RequestParam(required = false) Long machineId,
                               @RequestParam(defaultValue = "100") int limit) {
        return service.list(status, active, machineId, limit);
    }

    @PostMapping("/{id}/acknowledge")
    public AlertDto acknowledge(@PathVariable Long id, Authentication auth) {
        return service.acknowledge(id, auth.getName());
    }

    @PostMapping("/{id}/resolve")
    public AlertDto resolve(@PathVariable Long id, @Valid @RequestBody(required = false) ResolveRequest req,
                            Authentication auth) {
        return service.resolve(id, auth.getName(), req);
    }
}
