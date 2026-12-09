package com.jmi.pdm.service;

import com.jmi.pdm.config.PdmProperties;
import com.jmi.pdm.domain.Machine;
import com.jmi.pdm.domain.MachineStatus;
import com.jmi.pdm.domain.SensorReading;
import com.jmi.pdm.dto.Dtos.*;
import com.jmi.pdm.repository.jpa.MachineRepository;
import com.jmi.pdm.repository.mongo.SensorReadingRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;

/**
 * The core pipeline of the system (steps 6-7 of the algorithm in the synopsis):
 *   1. persist the raw telemetry in MongoDB        (never lost, even if the model is down)
 *   2. build the feature vector, call the ML service
 *   3. update machine health and raise / fold an alert in MySQL
 *   4. store the verdict + latency measurements next to the raw reading
 */
@Service
public class SensorIngestionService {

    private final MachineRepository machines;
    private final SensorReadingRepository readings;
    private final PredictionClient predictionClient;
    private final MonitoringService monitoring;
    private final PdmProperties props;

    public SensorIngestionService(MachineRepository machines, SensorReadingRepository readings,
                                  PredictionClient predictionClient, MonitoringService monitoring,
                                  PdmProperties props) {
        this.machines = machines;
        this.readings = readings;
        this.predictionClient = predictionClient;
        this.monitoring = monitoring;
        this.props = props;
    }

    public IngestionResult ingest(SensorReadingRequest req, String source) {
        long t0 = System.nanoTime();
        Machine machine = resolveMachine(req);
        Instant ts = req.timestamp() != null ? req.timestamp() : Instant.now();
        String type = req.type() != null ? req.type() : machine.getType().name();

        // 1) raw telemetry first
        SensorReading r = new SensorReading();
        r.setMachineId(machine.getId());
        r.setMachineCode(machine.getMachineCode());
        r.setType(type);
        r.setTimestamp(ts);
        r.setSource(source);
        r.setAirTemperature(req.airTemperature());
        r.setProcessTemperature(req.processTemperature());
        r.setRotationalSpeed(req.rotationalSpeed());
        r.setTorque(req.torque());
        r.setToolWear(req.toolWear());
        r.setPredictionStatus(SensorReading.PREDICTION_UNAVAILABLE);
        r = readings.save(r);

        // 2) prediction
        MlRequest mlRequest = new MlRequest(type, req.airTemperature(), req.processTemperature(),
                req.rotationalSpeed(), req.torque(), req.toolWear());
        long m0 = System.nanoTime();
        Optional<MlPrediction> prediction = predictionClient.predict(mlRequest);
        double mlMs = (System.nanoTime() - m0) / 1_000_000.0;

        MachineStatus status = machine.getStatus();
        boolean raised = false;
        Long alertId = null;

        if (prediction.isPresent()) {
            MlPrediction p = prediction.get();
            AlertPolicy policy = AlertPolicy.resolve(props.getAlert(), p.threshold());

            // 3) machine state + alert
            MonitoringService.Outcome o = monitoring.applyPrediction(machine.getId(), p, r.getId(), policy, ts);
            status = o.status();
            raised = o.alertRaised();
            alertId = o.alertId();

            r.setPredictionStatus(SensorReading.PREDICTION_OK);
            r.setFailureProbability(p.failureProbability());
            r.setFailurePredicted(p.failurePredicted());
            r.setPredictedMode(p.predictedMode());
            r.setModeProbabilities(p.failureModes());
            r.setModelVersion(p.modelVersion());
            r.setAlertRaised(raised);
        } else {
            monitoring.touch(machine.getId(), ts);
        }

        // 4) latency bookkeeping (ingestion -> alert/state update finished)
        r.setMlLatencyMs(round(mlMs));
        r.setTotalLatencyMs(round((System.nanoTime() - t0) / 1_000_000.0));
        r = readings.save(r);

        return new IngestionResult(SensorReadingDto.from(r), status, raised, alertId);
    }

    private Machine resolveMachine(SensorReadingRequest req) {
        if (req.machineId() != null) {
            return machines.findById(req.machineId())
                    .orElseThrow(() -> new NotFoundException("Machine " + req.machineId() + " not found"));
        }
        if (req.machineCode() != null && !req.machineCode().isBlank()) {
            return machines.findByMachineCode(req.machineCode())
                    .orElseThrow(() -> new NotFoundException("Machine '" + req.machineCode() + "' not found"));
        }
        throw new IllegalArgumentException("Either machineId or machineCode is required");
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
