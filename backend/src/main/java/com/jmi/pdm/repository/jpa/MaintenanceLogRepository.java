package com.jmi.pdm.repository.jpa;

import com.jmi.pdm.domain.MaintenanceLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MaintenanceLogRepository extends JpaRepository<MaintenanceLog, Long> {
    List<MaintenanceLog> findAllByOrderByPerformedAtDesc(Pageable pageable);
    void deleteByMachineId(Long machineId);
    List<MaintenanceLog> findByMachineIdOrderByPerformedAtDesc(Long machineId, Pageable pageable);
}
