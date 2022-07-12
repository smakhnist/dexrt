package com.aa.dexrt.controller.dto;

import java.util.Date;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class HealthMonitorDto {
    private CurrMaxAvgDto dexQuotesCallTime;
    private CurrMaxAvgDto dexQuotesCallTotalTime;
    private CurrMaxAvgDto dexQuotesPoolQueueSize;

    private CurrMaxAvgDto deliveryPoolQueueSize;
    private Date lastDexPriceServiceUpdateTime;

    private int activeSessions;
    private int subscriptionItems;
}
