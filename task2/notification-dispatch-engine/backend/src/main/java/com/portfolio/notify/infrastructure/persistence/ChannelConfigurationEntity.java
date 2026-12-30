package com.portfolio.notify.infrastructure.persistence;

import com.portfolio.notify.domain.NotificationChannel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "channel_configuration")
public class ChannelConfigurationEntity {
    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 24)
    private NotificationChannel channel;
    @Column(nullable = false)
    private boolean enabled;
    @Column(nullable = false)
    private boolean simulateFailure;

    protected ChannelConfigurationEntity() { }
    public ChannelConfigurationEntity(NotificationChannel channel, boolean enabled, boolean simulateFailure) {
        this.channel = channel;
        this.enabled = enabled;
        this.simulateFailure = simulateFailure;
    }
    public NotificationChannel getChannel() { return channel; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isSimulateFailure() { return simulateFailure; }
    public void setSimulateFailure(boolean simulateFailure) { this.simulateFailure = simulateFailure; }
}
