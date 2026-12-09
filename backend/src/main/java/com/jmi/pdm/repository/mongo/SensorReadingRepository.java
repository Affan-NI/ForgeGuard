package com.jmi.pdm.repository.mongo;

import com.jmi.pdm.domain.SensorReading;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

public interface SensorReadingRepository extends MongoRepository<SensorReading, String> {
    /** Newest first. Use PageRequest.of(0, n) to limit. */
    List<SensorReading> findByMachineIdOrderByTimestampDesc(Long machineId, Pageable pageable);
    List<SensorReading> findAllByOrderByTimestampDesc(Pageable pageable);
    List<SensorReading> findTop200ByTotalLatencyMsNotNullOrderByTimestampDesc();
    long countByTimestampAfter(Instant since);
    long deleteByMachineId(Long machineId);
}
