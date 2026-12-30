package com.parking.api;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
@SpringBootApplication(scanBasePackages = "com.parking")
@EntityScan("com.parking.infrastructure.entity")
@EnableJpaRepositories("com.parking.infrastructure.repository")
public class ParkingApiApplication {
    public static void main(String[] args) { SpringApplication.run(ParkingApiApplication.class, args); }
}
