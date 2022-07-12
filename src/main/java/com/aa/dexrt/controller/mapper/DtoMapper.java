package com.aa.dexrt.controller.mapper;

import java.util.Date;

import com.aa.dexrt.controller.dto.CurrMaxAvgDto;
import com.aa.dexrt.controller.dto.HealthMonitorDto;
import com.aa.dexrt.service.HealthMonitor;
import com.aa.dexrt.service.RTFeedPublisherStats;
import com.aa.dexrt.util.CurrMaxAvg;
import org.springframework.stereotype.Component;

@Component
public class DtoMapper {

    public HealthMonitorDto toDto(HealthMonitor healthMonitor, RTFeedPublisherStats rtFeedPublisherStats) {
        HealthMonitorDto healthMonitorDto = new HealthMonitorDto();

        healthMonitorDto.setDexQuotesCallTime(toDto(healthMonitor.getDexQuotesCallTime()));
        healthMonitorDto.setDexQuotesCallTotalTime(toDto(healthMonitor.getDexQuotesCallTotalTime()));
        healthMonitorDto.setDexQuotesPoolQueueSize(toDto(healthMonitor.getDexQuotesPoolQueueSize()));

        healthMonitorDto.setDeliveryPoolQueueSize(toDto(healthMonitor.getDeliveryPoolQueueSize()));

        healthMonitorDto.setLastDexPriceServiceUpdateTime(new Date(healthMonitor.getLastDexPriceServiceUpdateTime().get()));

        healthMonitorDto.setActiveSessions(rtFeedPublisherStats.getActiveSessions());
        healthMonitorDto.setSubscriptionItems(rtFeedPublisherStats.getSubscriptionItems());

        return healthMonitorDto;
    }

    private CurrMaxAvgDto toDto(CurrMaxAvg currMaxAvg){
        CurrMaxAvgDto dto = new CurrMaxAvgDto();
        dto.setMax(currMaxAvg.getMax().get());
        dto.setCurrent(currMaxAvg.getCurrent().get());
        dto.setAvg((long)currMaxAvg.getAvg().get());
        return dto;
    }
}
