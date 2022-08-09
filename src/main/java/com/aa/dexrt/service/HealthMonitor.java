package com.aa.dexrt.service;

import java.util.concurrent.atomic.AtomicLong;

import com.aa.dexrt.util.AtomicAverage;
import com.aa.dexrt.util.CurrMaxAvg;
import lombok.Getter;
import org.springframework.stereotype.Component;

@Component
@Getter
public class HealthMonitor {
    private final AtomicLong lastDexPriceServiceUpdateTime = new AtomicLong();
    private final AtomicLong lastDatabankUpdateTime = new AtomicLong();

    private final CurrMaxAvg dexQuotesCallTotalTime = new CurrMaxAvg();
    private final CurrMaxAvg dexCacheUpdateCallTotalTime = new CurrMaxAvg();

    private final CurrMaxAvg deliveryPoolQueueSize = new CurrMaxAvg();

    public HealthMonitor reset() {
        dexQuotesCallTotalTime.reset();
        dexCacheUpdateCallTotalTime.reset();

        deliveryPoolQueueSize.reset();

        lastDexPriceServiceUpdateTime.set(0);
        return this;
    }
}
