package com.jmi.pdm.repository.jpa;

import com.jmi.pdm.domain.Alert;
import com.jmi.pdm.domain.AlertStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AlertRepository extends JpaRepository<Alert, Long> {
    List<Alert> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<Alert> findByStatusOrderByCreatedAtDesc(AlertStatus status, Pageable pageable);
    List<Alert> findByStatusInOrderByCreatedAtDesc(Collection<AlertStatus> statuses, Pageable pageable);
    List<Alert> findByMachineIdOrderByCreatedAtDesc(Long machineId, Pageable pageable);
    long countByStatus(AlertStatus status);
    void deleteByMachineId(Long machineId);
    long countByMachineIdAndStatusIn(Long machineId, Collection<AlertStatus> statuses);
    Optional<Alert> findFirstByMachineIdAndStatusInOrderByCreatedAtDesc(Long machineId, Collection<AlertStatus> statuses);
}
