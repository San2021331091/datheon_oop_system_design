package com.portfolio.notify.presentation.dto;

import java.util.List;

public record NotificationStatsResponse(long total, long successful, long failed, long activeChannels,
                                        double successRate, List<ChannelStat> channelDistribution,
                                        List<DailyActivity> dailyActivity) {
    public record ChannelStat(String channel, long count, double percentage) { }
    public record DailyActivity(String day, long total, long successful, long failed) { }
}
