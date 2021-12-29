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
    private double avgConcurrentCallsAmount;

    private long currentDexPriceAPICallTime;
    private long maxDexPriceAPICallTime;
    private double avgDexPriceAPICallTime;

    private long maxFullIterationTime;
    private long currentFullIterationTime;
    private double avgFullIterationTime;

    private long errorResponseAmount;
    private long callExceptionAmount;

    private int activeSessions;
    private int subscriptionItems;
    private int currentPoolSize;
}
