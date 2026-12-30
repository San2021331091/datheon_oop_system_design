package com.portfolio.notify.presentation.controller;

import com.portfolio.notify.application.registry.NotificationSenderRegistry;
import com.portfolio.notify.application.port.NotificationStatusProvider;
import com.portfolio.notify.domain.ChannelConfiguration;
import com.portfolio.notify.application.service.NotificationHistoryService;
import com.portfolio.notify.application.service.NotificationService;
import com.portfolio.notify.domain.NotificationChannel;
import com.portfolio.notify.domain.NotificationRequest;
import com.portfolio.notify.domain.NotificationStatus;
import com.portfolio.notify.presentation.dto.ChannelConfigurationRequest;
import com.portfolio.notify.presentation.dto.ChannelView;
import com.portfolio.notify.presentation.dto.NotificationResponse;
import com.portfolio.notify.presentation.dto.NotificationStatsResponse;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private static final Map<NotificationChannel, String> DESCRIPTIONS = Map.of(
            NotificationChannel.EMAIL, "Email dispatch preview",
            NotificationChannel.SMS, "Text message dispatch preview",
            NotificationChannel.SLACK, "Slack workspace dispatch preview",
            NotificationChannel.WHATSAPP, "WhatsApp Business dispatch preview");

    private final NotificationService notificationService;
    private final NotificationHistoryService historyService;
    private final NotificationSenderRegistry registry;
    private final com.portfolio.notify.application.port.NotificationConfigurationProvider configurationProvider;
    private final NotificationStatusProvider statusProvider;

    public NotificationController(NotificationService notificationService, NotificationHistoryService historyService,
                                  NotificationSenderRegistry registry,
                                  com.portfolio.notify.application.port.NotificationConfigurationProvider configurationProvider,
                                  NotificationStatusProvider statusProvider) {
        this.notificationService = notificationService;
        this.historyService = historyService;
        this.registry = registry;
        this.configurationProvider = configurationProvider;
        this.statusProvider = statusProvider;
    }

    @PostMapping("/send")
    @ResponseStatus(HttpStatus.CREATED)
    public NotificationResponse send(@Valid @RequestBody NotificationRequest request) {
        return NotificationResponse.from(notificationService.send(request));
    }

    @GetMapping
    public List<NotificationResponse> list(@RequestParam(required = false) String q,
                                           @RequestParam(required = false) NotificationChannel channel,
                                           @RequestParam(required = false) NotificationStatus status) {
        return historyService.search(q, channel, status).stream().map(NotificationResponse::from).toList();
    }

    @GetMapping("/{id}")
    public NotificationResponse get(@PathVariable Long id) {
        return historyService.get(id).map(NotificationResponse::from).orElseThrow(() ->
                new NotificationNotFoundException(id));
    }

    @GetMapping("/stats")
    public NotificationStatsResponse stats() {
        List<NotificationResponse> records = historyService.search(null, null, null).stream()
                .map(NotificationResponse::from).toList();
        long total = records.size();
        long successful = records.stream().filter(record -> record.status() == NotificationStatus.SUCCESS).count();
        long failed = total - successful;
        List<NotificationStatsResponse.ChannelStat> distribution = registry.channels().stream()
                .map(channel -> {
                    long count = records.stream().filter(record -> channel.name().equals(record.channel())).count();
                    double percent = total == 0 ? 0 : Math.round(count * 1000.0 / total) / 10.0;
                    return new NotificationStatsResponse.ChannelStat(channel.name(), count, percent);
                }).toList();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        List<NotificationStatsResponse.DailyActivity> activity = java.util.stream.IntStream.rangeClosed(0, 6)
                .mapToObj(offset -> today.minusDays(6L - offset))
                .map(day -> {
                    List<NotificationResponse> matches = records.stream().filter(record ->
                            record.createdAt().atZone(ZoneOffset.UTC).toLocalDate().equals(day)).toList();
                    long daySuccess = matches.stream().filter(record -> record.status() == NotificationStatus.SUCCESS).count();
                    return new NotificationStatsResponse.DailyActivity(day.getDayOfWeek().name().substring(0, 3),
                            matches.size(), daySuccess, matches.size() - daySuccess);
                }).toList();
        long active = registry.channels().stream().filter(statusProvider::isEnabled).count();
        double rate = total == 0 ? 0 : Math.round(successful * 1000.0 / total) / 10.0;
        return new NotificationStatsResponse(total, successful, failed, active, rate, distribution, activity);
    }

    @GetMapping("/channels")
    public List<ChannelView> channels() {
        return registry.channels().stream().map(channel -> {
            ChannelConfiguration configuration = configurationProvider.getConfiguration(channel);
            return new ChannelView(channel.name().toLowerCase(), title(channel), DESCRIPTIONS.getOrDefault(channel, "Demo channel"),
                    statusProvider.isEnabled(channel), configuration.simulateFailure(), true);
        }).toList();
    }

    @PutMapping("/channels/{channel}/config")
    public ChannelView configure(@PathVariable NotificationChannel channel,
                                 @Valid @RequestBody ChannelConfigurationRequest request) {
        if (!registry.channels().contains(channel)) throw new com.portfolio.notify.application.registry.UnsupportedChannelException(channel);
        ChannelConfiguration saved = configurationProvider.update(channel,
                new ChannelConfiguration(request.enabled(), request.simulateFailure()));
        return new ChannelView(channel.name().toLowerCase(), title(channel), DESCRIPTIONS.getOrDefault(channel, "Demo channel"),
                saved.enabled(), saved.simulateFailure(), true);
    }

    private String title(NotificationChannel channel) {
        String name = channel.name().toLowerCase();
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
