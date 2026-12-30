package com.parking.desktop.config;


import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Application configuration for the desktop process. Services, persistence
 * adapters and screen controllers are all picked up from com.parking; the
 * REST module is not on the desktop classpath, so nothing web-related starts.
 */
@SpringBootApplication(scanBasePackages = "com.parking")
@EntityScan("com.parking.infrastructure.entity")
@EnableJpaRepositories("com.parking.infrastructure.repository")
public class ParkingDesktopConfig {
}
