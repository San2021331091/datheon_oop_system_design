package com.portfolio.notify.presentation.dto;

import java.time.Instant;

public record HealthResponse(String status, String service, String version, Instant timestamp) {
}
