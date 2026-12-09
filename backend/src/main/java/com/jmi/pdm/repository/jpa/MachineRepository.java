package com.jmi.pdm.repository.jpa;

import com.jmi.pdm.domain.Machine;
import com.jmi.pdm.domain.MachineStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MachineRepository extends JpaRepository<Machine, Long> {
    Optional<Machine> findByMachineCode(String machineCode);
    boolean existsByMachineCode(String machineCode);
    long countByStatus(MachineStatus status);
    List<Machine> findBySimulatedTrueOrderByMachineCode();
    List<Machine> findAllByOrderByMachineCodeAsc();
}
