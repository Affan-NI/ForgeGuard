package com.jmi.pdm.service;

import com.jmi.pdm.config.PdmProperties;
import com.jmi.pdm.domain.Machine;
import com.jmi.pdm.domain.MachineStatus;
import com.jmi.pdm.dto.Dtos.IngestionResult;
import com.jmi.pdm.dto.Dtos.SensorReadingRequest;
import com.jmi.pdm.dto.Dtos.SimulatorStatus;
import com.jmi.pdm.repository.jpa.MachineRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Stands in for the factory floor: every tick it replays one AI4I-2020 row per simulated machine through
 * exactly the same ingestion pipeline a real sensor gateway would use (see SensorIngestionService).
 * Replacing it with an MQTT/HTTP gateway only means calling POST /api/sensors instead.
 */
@Service
public class SimulatorService {

    private static final Logger log = LoggerFactory.getLogger(SimulatorService.class);

    private static final class Pool {
        final List<double[]> normal = new ArrayList<>();
        final List<double[]> failure = new ArrayList<>();
    }

    private final MachineRepository machines;
    private final SensorIngestionService ingestion;
    private final PdmProperties props;
    private final AtomicBoolean running;
    private final Map<String, Pool> pools = new HashMap<>();

    public SimulatorService(MachineRepository machines, SensorIngestionService ingestion, PdmProperties props) {
        this.machines = machines;
        this.ingestion = ingestion;
        this.props = props;
        this.running = new AtomicBoolean(props.getSimulator().isEnabled());
    }

    /** Loads data/ai4i2020.csv (columns: UDI, Product ID, Type, air, process, rpm, torque, wear, failure, ...). */
    @PostConstruct
    void loadDataset() {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new ClassPathResource("data/ai4i2020.csv").getInputStream(), StandardCharsets.UTF_8))) {
            br.readLine(); // header
            String line;
            int rows = 0;
            while ((line = br.readLine()) != null) {
                String[] p = line.split(",");
                if (p.length < 9) {
                    continue;
                }
                double[] v = {Double.parseDouble(p[3]), Double.parseDouble(p[4]), Double.parseDouble(p[5]),
                        Double.parseDouble(p[6]), Double.parseDouble(p[7])};
                Pool pool = pools.computeIfAbsent(p[2].trim(), k -> new Pool());
                (p[8].trim().equals("1") ? pool.failure : pool.normal).add(v);
                rows++;
            }
            log.info("Simulator dataset loaded: {} rows", rows);
        } catch (IOException | RuntimeException e) {
            log.error("Could not load simulator dataset - simulator disabled", e);
            pools.clear();
            running.set(false);
        }
    }

    @Scheduled(fixedDelayString = "${pdm.simulator.interval-ms:4000}", initialDelayString = "${pdm.simulator.initial-delay-ms:10000}")
    public void tick() {
        if (!running.get() || pools.isEmpty()) {
            return;
        }
        for (Machine m : machines.findBySimulatedTrueOrderByMachineCode()) {
            if (m.getStatus() == MachineStatus.MAINTENANCE) {
                continue;
            }
            try {
                ingestion.ingest(nextReading(m), "SIMULATOR");
            } catch (RuntimeException e) {
                log.warn("Simulator tick failed for {}: {}", m.getMachineCode(), e.getMessage());
            }
        }
    }

    private SensorReadingRequest nextReading(Machine m) {
        Pool pool = pools.get(m.getType().name());
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        boolean wantFailure = rnd.nextDouble() < props.getSimulator().getFailureRate() && !pool.failure.isEmpty();
        List<double[]> source = wantFailure ? pool.failure : pool.normal;
        double[] v = source.get(rnd.nextInt(source.size()));
        return new SensorReadingRequest(m.getId(), null, m.getType().name(), v[0], v[1], v[2], v[3], v[4], null);
    }

    /** Pushes a synthetic reading that breaks one of the documented physical limits (demo / testing aid). */
    public IngestionResult inject(Long machineId, String mode) {
        Machine m = machines.findById(machineId)
                .orElseThrow(() -> new NotFoundException("Machine " + machineId + " not found"));
        double[] v;
        switch (mode.trim().toUpperCase()) {
            case "HDF" -> v = new double[]{303.0, 310.5, 1300, 45.0, 90};    // small temp. delta + low speed
            case "PWF" -> v = new double[]{300.0, 310.0, 2000, 70.0, 60};    // ~14.7 kW > 9 kW limit
            case "OSF" -> v = new double[]{300.0, 310.0, 1450, 62.0, 220};   // wear x torque = 13,640 min.Nm
            case "TWF" -> v = new double[]{300.0, 310.0, 1500, 40.0, 225};   // tool in the 200-240 min danger zone
            default -> throw new IllegalArgumentException("mode must be one of TWF, HDF, PWF, OSF");
        }
        return ingestion.ingest(new SensorReadingRequest(m.getId(), null, m.getType().name(),
                v[0], v[1], v[2], v[3], v[4], null), "SIMULATOR");
    }

    public void start() { running.set(!pools.isEmpty()); }
    public void stop() { running.set(false); }

    public SimulatorStatus status() {
        return new SimulatorStatus(running.get(), props.getSimulator().getIntervalMs(),
                props.getSimulator().getFailureRate(), machines.findBySimulatedTrueOrderByMachineCode().size());
    }
}
