package com.portfolio.notify.presentation.controller;

import com.portfolio.notify.presentation.dto.HealthResponse;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    @GetMapping("/api/health")
    public HealthResponse health() {
        return new HealthResponse("UP", "Notification Dispatch Engine", "1.0.0", Instant.now());
    }
}
