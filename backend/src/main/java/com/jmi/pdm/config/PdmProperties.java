package com.jmi.pdm.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed binding of the {@code pdm.*} block of application.yml. */
@ConfigurationProperties(prefix = "pdm")
public class PdmProperties {

    private final Jwt jwt = new Jwt();
    private final Ml ml = new Ml();
    private final Alert alert = new Alert();
    private final Simulator simulator = new Simulator();
    private final Seed seed = new Seed();

    public Jwt getJwt() { return jwt; }
    public Ml getMl() { return ml; }
    public Alert getAlert() { return alert; }
    public Simulator getSimulator() { return simulator; }
    public Seed getSeed() { return seed; }

    public static class Jwt {
        private String secret;
        private long expirationMinutes = 480;
        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }
        public long getExpirationMinutes() { return expirationMinutes; }
        public void setExpirationMinutes(long expirationMinutes) { this.expirationMinutes = expirationMinutes; }
    }

    public static class Ml {
        private String baseUrl = "http://localhost:8000";
        private int connectTimeoutMs = 1500;
        private int readTimeoutMs = 4000;
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public int getConnectTimeoutMs() { return connectTimeoutMs; }
        public void setConnectTimeoutMs(int v) { this.connectTimeoutMs = v; }
        public int getReadTimeoutMs() { return readTimeoutMs; }
        public void setReadTimeoutMs(int v) { this.readTimeoutMs = v; }
    }

    public static class Alert {
        /** null/empty = use the threshold recommended by the model. */
        private Double threshold;
        private double warningRatio = 0.6;
        private double criticalThreshold = 0.9;
        public Double getThreshold() { return threshold; }
        public void setThreshold(Double threshold) { this.threshold = threshold; }
        public double getWarningRatio() { return warningRatio; }
        public void setWarningRatio(double warningRatio) { this.warningRatio = warningRatio; }
        public double getCriticalThreshold() { return criticalThreshold; }
        public void setCriticalThreshold(double criticalThreshold) { this.criticalThreshold = criticalThreshold; }
    }

    public static class Simulator {
        private boolean enabled = true;
        private long intervalMs = 4000;
        private double failureRate = 0.04;
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public long getIntervalMs() { return intervalMs; }
        public void setIntervalMs(long intervalMs) { this.intervalMs = intervalMs; }
        public double getFailureRate() { return failureRate; }
        public void setFailureRate(double failureRate) { this.failureRate = failureRate; }
    }

    public static class Seed {
        private boolean demoData = true;
        private String operatorPassword = "operator123";
        private String engineerPassword = "engineer123";
        public boolean isDemoData() { return demoData; }
        public void setDemoData(boolean demoData) { this.demoData = demoData; }
        public String getOperatorPassword() { return operatorPassword; }
        public void setOperatorPassword(String v) { this.operatorPassword = v; }
        public String getEngineerPassword() { return engineerPassword; }
        public void setEngineerPassword(String v) { this.engineerPassword = v; }
    }
}
