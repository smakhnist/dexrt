package com.aa.dexrt.controller.mapper;

import com.aa.dexrt.controller.dto.HealthMonitorDto;
import com.aa.dexrt.service.HealthMonitor;
import com.aa.dexrt.service.RTFeedPublisherStats;
import org.springframework.stereotype.Component;

@Component
public class DtoMapper {

    public HealthMonitorDto toDto(HealthMonitor healthMonitor, RTFeedPublisherStats rtFeedPublisherStats) {
        HealthMonitorDto healthMonitorDto = new HealthMonitorDto();
        // concurrent calls amount statistics
        healthMonitorDto.setAvgConcurrentCallsAmount((long)healthMonitor.getAvgConcurrentCallsAmount().get());
        healthMonitorDto.setMaxConcurrentCallsAmount(healthMonitor.getMaxConcurrentCallsAmount().get());
        healthMonitorDto.setCurrentConcurrentCallsAmount(healthMonitor.getCurrentConcurrentCallsAmount().get());

        // individual call time stats
        healthMonitorDto.setAvgDexPriceAPICallTime((long) healthMonitor.getAvgDexPriceAPICallTime().get());
        healthMonitorDto.setMaxDexPriceAPICallTime(healthMonitor.getMaxDexPriceAPICallTime().get());
        healthMonitorDto.setCurrentDexPriceAPICallTime(healthMonitor.getCurrentDexPriceAPICallTime().get());

        // full iteration stats
        healthMonitorDto.setAvgFullIterationTime((long)healthMonitor.getAvgFullIterationTime().get());
        healthMonitorDto.setMaxFullIterationTime(healthMonitor.getMaxFullIterationTime().get());
        healthMonitorDto.setCurrentFullIterationTime(healthMonitor.getCurrentFullIterationTime().get());

        healthMonitorDto.setErrorResponseAmount(healthMonitor.getErrorResponseAmount().get());
        healthMonitorDto.setCallExceptionAmount(healthMonitor.getCallExceptionAmount().get());

        healthMonitorDto.setActiveSessions(rtFeedPublisherStats.getActiveSessions());
        healthMonitorDto.setSubscriptionItems(rtFeedPublisherStats.getSubscriptionItems());
        healthMonitorDto.setCurrentPoolSize(rtFeedPublisherStats.getCurrentPoolSize());

        return healthMonitorDto;
    }

}
