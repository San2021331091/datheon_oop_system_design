package com.portfolio.notify.presentation.dto;

public record ChannelView(String id, String name, String description, boolean enabled,
                          boolean simulateFailure, boolean demo) {
}
