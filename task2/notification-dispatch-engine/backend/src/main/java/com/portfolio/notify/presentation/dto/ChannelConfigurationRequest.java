package com.portfolio.notify.presentation.dto;

import jakarta.validation.constraints.NotNull;

public record ChannelConfigurationRequest(@NotNull Boolean enabled, @NotNull Boolean simulateFailure) {
}
