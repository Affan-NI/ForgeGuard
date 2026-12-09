package com.jmi.pdm;

import com.jmi.pdm.config.PdmProperties;
import com.jmi.pdm.domain.AlertSeverity;
import com.jmi.pdm.domain.MachineStatus;
import com.jmi.pdm.service.AlertPolicy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AlertPolicyTest {

    private final AlertPolicy policy = new AlertPolicy(0.5, 0.6, 0.9);

    @Test
    void mapsProbabilityToMachineStatus() {
        assertEquals(MachineStatus.HEALTHY, policy.statusFor(0.10));
        assertEquals(MachineStatus.WARNING, policy.statusFor(0.35));   // >= 0.6 * 0.5
        assertEquals(MachineStatus.CRITICAL, policy.statusFor(0.50));
        assertEquals(MachineStatus.CRITICAL, policy.statusFor(0.99));
    }

    @Test
    void alertsFromThresholdInclusive() {
        assertFalse(policy.shouldAlert(0.499));
        assertTrue(policy.shouldAlert(0.50));
    }

    @Test
    void severityHighUntilCriticalThreshold() {
        assertEquals(AlertSeverity.HIGH, policy.severityFor(0.60));
        assertEquals(AlertSeverity.CRITICAL, policy.severityFor(0.95));
    }

    @Test
    void configuredThresholdOverridesModelRecommendation() {
        PdmProperties.Alert cfg = new PdmProperties.Alert();
        assertEquals(0.38, AlertPolicy.resolve(cfg, 0.38).threshold(), 1e-9);
        cfg.setThreshold(0.7);
        assertEquals(0.7, AlertPolicy.resolve(cfg, 0.38).threshold(), 1e-9);
    }

    @Test
    void rejectsInvalidThreshold() {
        assertThrows(IllegalArgumentException.class, () -> new AlertPolicy(0.0, 0.6, 0.9));
        assertThrows(IllegalArgumentException.class, () -> new AlertPolicy(1.5, 0.6, 0.9));
    }
}
