package com.jmi.pdm.web.api;

import com.jmi.pdm.domain.SensorReading;
import com.jmi.pdm.dto.Dtos.IngestionResult;
import com.jmi.pdm.dto.Dtos.SensorReadingDto;
import com.jmi.pdm.dto.Dtos.SensorReadingRequest;
import com.jmi.pdm.repository.mongo.SensorReadingRepository;
import com.jmi.pdm.service.SensorIngestionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/api/sensors")
public class SensorController {

    private final SensorIngestionService ingestion;
    private final SensorReadingRepository readings;

    public SensorController(SensorIngestionService ingestion, SensorReadingRepository readings) {
        this.ingestion = ingestion;
        this.readings = readings;
    }

    /** Ingest one telemetry sample: stores it, scores it, updates health and raises alerts. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IngestionResult ingest(@Valid @RequestBody SensorReadingRequest req) {
        return ingestion.ingest(req, "API");
    }

    /** Last N readings of a machine, oldest first (ready to plot). */
    @GetMapping("/machine/{machineId}")
    public List<SensorReadingDto> history(@PathVariable Long machineId,
                                          @RequestParam(defaultValue = "60") int limit) {
        List<SensorReading> newestFirst = readings.findByMachineIdOrderByTimestampDesc(machineId, page(limit));
        List<SensorReading> ascending = new ArrayList<>(newestFirst);
        Collections.reverse(ascending);
        return ascending.stream().map(SensorReadingDto::from).toList();
    }

    /** Latest readings across all machines, newest first. */
    @GetMapping("/recent")
    public List<SensorReadingDto> recent(@RequestParam(defaultValue = "50") int limit) {
        return readings.findAllByOrderByTimestampDesc(page(limit)).stream().map(SensorReadingDto::from).toList();
    }

    private static PageRequest page(int limit) {
        return PageRequest.of(0, Math.max(1, Math.min(limit, 1000)));
    }
}
