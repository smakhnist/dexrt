package com.aa.dexrt.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class HealthMonitorDto {
    private long currentConcurrentCallsAmount;
    private long maxConcurrentCallsAmount;
    private long avgConcurrentCallsAmount;

    private long currentDexPriceAPICallTime;
    private long maxDexPriceAPICallTime;
    private long avgDexPriceAPICallTime;

    private long maxFullIterationTime;
    private long currentFullIterationTime;
    private long avgFullIterationTime;

    private long errorResponseAmount;
    private long callExceptionAmount;

    private int activeSessions;
    private int subscriptionItems;
    private int currentPoolSize;
}
