package com.parking.desktop.config;


import com.parking.domain.strategy.SlotCompatibilityPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Clock;
import java.time.ZoneId;

/** Beans the application services need, supplied by the desktop app (no web layer). */
@Configuration
public class DesktopConfig {
    @Bean public Clock clock() { return Clock.system(ZoneId.of("Asia/Dhaka")); }
    @Bean public SlotCompatibilityPolicy slotCompatibilityPolicy() { return new SlotCompatibilityPolicy(); }
}
