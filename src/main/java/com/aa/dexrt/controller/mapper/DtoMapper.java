package com.aa.dexrt.controller.mapper;

import java.util.Map;
import java.util.stream.Collectors;

import com.aa.dexrt.controller.dto.HealthMonitorDto;
import com.aa.dexrt.service.HealthMonitor;
import org.springframework.stereotype.Component;

@Component
public class DtoMapper {

    public HealthMonitorDto toDto(HealthMonitor healthMonitor){
        HealthMonitorDto healthMonitorDto = new HealthMonitorDto();

        // individual call time stats
        healthMonitorDto.setAvgDexPriceAPICallTime(healthMonitor.getAvgDexPriceAPICallTime().get());
        healthMonitorDto.setMaxDexPriceAPICallTime(healthMonitor.getMaxDexPriceAPICallTime().get());
        healthMonitorDto.setCurrentDexPriceAPICallTime(healthMonitor.getCurrentDexPriceAPICallTime().get());

        // full iteration stats
        healthMonitorDto.setAvgFullIterationTime(healthMonitor.getAvgFullIterationTime().get());
        healthMonitorDto.setMaxFullIterationTime(healthMonitor.getMaxFullIterationTime().get());
        healthMonitorDto.setCurrentFullIterationTime(healthMonitor.getCurrentFullIterationTime().get());

        healthMonitorDto.setErrorResponseAmount(healthMonitor.getErrorResponseAmount().get());
        healthMonitorDto.setActiveSessions(healthMonitor.getActiveSessions().get());
        healthMonitorDto.setSubscriptionItems(healthMonitor.getSubscriptionItems());

        return healthMonitorDto;
    }

}
