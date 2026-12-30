package com.portfolio.notify.domain;

public record ChannelConfiguration(boolean enabled, boolean simulateFailure) {
    public static ChannelConfiguration demoDefaults() {
        return new ChannelConfiguration(true, false);
    }
}
