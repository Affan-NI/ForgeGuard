package com.jmi.pdm.service;

import com.jmi.pdm.config.PdmProperties;
import com.jmi.pdm.domain.AlertSeverity;
import com.jmi.pdm.domain.MachineStatus;

/**
 * Pure decision logic ("is this probability alarming?"), kept free of Spring/DB so it is trivially testable.
 *
 *  p <  warningRatio * threshold          -> HEALTHY
 *  warningRatio * threshold <= p < thr    -> WARNING   (no alert record)
 *  p >= threshold                         -> CRITICAL machine + alert (HIGH, or CRITICAL when p >= criticalThreshold)
 */
public final class AlertPolicy {

    private final double threshold;
    private final double warningRatio;
    private final double criticalThreshold;

    public AlertPolicy(double threshold, double warningRatio, double criticalThreshold) {
        if (threshold <= 0 || threshold > 1) {
            throw new IllegalArgumentException("threshold must be in (0, 1]");
        }
        if (warningRatio <= 0 || warningRatio > 1) {
            throw new IllegalArgumentException("warningRatio must be in (0, 1]");
        }
        this.threshold = threshold;
        this.warningRatio = warningRatio;
        this.criticalThreshold = Math.max(criticalThreshold, threshold);
    }

    /** Configured threshold wins; otherwise use the operating point recommended by the trained model. */
    public static AlertPolicy resolve(PdmProperties.Alert cfg, double modelThreshold) {
        double t = cfg.getThreshold() != null ? cfg.getThreshold() : modelThreshold;
        return new AlertPolicy(t, cfg.getWarningRatio(), cfg.getCriticalThreshold());
    }

    public boolean shouldAlert(double probability) {
        return probability >= threshold;
    }

    public MachineStatus statusFor(double probability) {
        if (probability >= threshold) {
            return MachineStatus.CRITICAL;
        }
        if (probability >= threshold * warningRatio) {
            return MachineStatus.WARNING;
        }
        return MachineStatus.HEALTHY;
    }

    public AlertSeverity severityFor(double probability) {
        return probability >= criticalThreshold ? AlertSeverity.CRITICAL : AlertSeverity.HIGH;
    }

    public double threshold() {
        return threshold;
    }
}
