package com.portfolio.notify.infrastructure.persistence;

import com.portfolio.notify.application.port.NotificationConfigurationProvider;
import com.portfolio.notify.application.port.NotificationStatusProvider;
import com.portfolio.notify.domain.ChannelConfiguration;
import com.portfolio.notify.domain.NotificationChannel;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class JpaChannelConfigurationProvider implements NotificationConfigurationProvider, NotificationStatusProvider {
    private final SpringDataChannelConfigurationRepository repository;

    public JpaChannelConfigurationProvider(SpringDataChannelConfigurationRepository repository) {
        this.repository = repository;
    }

    @PostConstruct
    @Transactional
    void addDefaults() {
        for (NotificationChannel channel : NotificationChannel.values()) {
            repository.findById(channel).orElseGet(() -> repository.save(
                    new ChannelConfigurationEntity(channel, true, false)));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ChannelConfiguration getConfiguration(NotificationChannel channel) {
        return repository.findById(channel)
                .map(value -> new ChannelConfiguration(value.isEnabled(), value.isSimulateFailure()))
                .orElseGet(ChannelConfiguration::demoDefaults);
    }

    @Override
    @Transactional
    public ChannelConfiguration update(NotificationChannel channel, ChannelConfiguration configuration) {
        ChannelConfigurationEntity entity = repository.findById(channel)
                .orElseGet(() -> new ChannelConfigurationEntity(channel, configuration.enabled(), configuration.simulateFailure()));
        entity.setEnabled(configuration.enabled());
        entity.setSimulateFailure(configuration.simulateFailure());
        repository.save(entity);
        return configuration;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isEnabled(NotificationChannel channel) { return getConfiguration(channel).enabled(); }
}
