package com.jmi.pdm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@EnableJpaRepositories(basePackages = "com.jmi.pdm.repository.jpa")
@EnableMongoRepositories(basePackages = "com.jmi.pdm.repository.mongo")
public class PredictiveMaintenanceApplication {
    public static void main(String[] args) {
        SpringApplication.run(PredictiveMaintenanceApplication.class, args);
    }
}
