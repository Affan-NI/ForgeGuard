package com.jmi.pdm.web.api;

import com.jmi.pdm.dto.Dtos.MachineDto;
import com.jmi.pdm.dto.Dtos.MachineRequest;
import com.jmi.pdm.service.MachineService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/machines")
public class MachineController {

    private final MachineService service;

    public MachineController(MachineService service) {
        this.service = service;
    }

    @GetMapping
    public List<MachineDto> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public MachineDto get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MachineDto create(@Valid @RequestBody MachineRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}")
    public MachineDto update(@PathVariable Long id, @Valid @RequestBody MachineRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
