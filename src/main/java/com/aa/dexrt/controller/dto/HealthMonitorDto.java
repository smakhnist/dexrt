package com.aa.dexrt.controller.dto;

import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class HealthMonitorDto {

    private CurrMaxAvgDto dexTotalCallsPerBlock;
    private CurrMaxAvgDto dexCallsFromMulticall;
    private CurrMaxAvgDto deliveryPoolQueueSize;
    private Date lastDexPriceServiceUpdateTime;

    private int activeSessions;
    private int subscriptionItems;
}
