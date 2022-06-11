package com.aa.dexrt.service;

import java.util.concurrent.atomic.AtomicLong;

import com.aa.dexrt.util.AtomicAverage;
import com.aa.dexrt.util.CurrMaxAvg;
import lombok.Getter;
import org.springframework.stereotype.Component;

@Component
@Getter
public class HealthMonitor {
    private final AtomicLong currentConcurrentCallsAmount = new AtomicLong();
    private final AtomicLong maxConcurrentCallsAmount = new AtomicLong();
    private final AtomicAverage avgConcurrentCallsAmount = new AtomicAverage();

    private final AtomicLong currentDexPriceAPICallTime = new AtomicLong();
    private final AtomicLong maxDexPriceAPICallTime = new AtomicLong();
    private final AtomicAverage avgDexPriceAPICallTime = new AtomicAverage();

    private final AtomicLong maxFullIterationTime = new AtomicLong();
    private final AtomicLong currentFullIterationTime = new AtomicLong();
    private final AtomicAverage avgFullIterationTime = new AtomicAverage();

    private final AtomicLong errorResponseAmount = new AtomicLong();
    private final AtomicLong callExceptionAmount = new AtomicLong();

    private final AtomicLong lastDexPriceServiceUpdateTime = new AtomicLong();

    private final CurrMaxAvg dexQuotesCallTime = new CurrMaxAvg();
    private final CurrMaxAvg dexQuotesCallTotalTime = new CurrMaxAvg();
    private final CurrMaxAvg dexQuotesPoolQueueSize = new CurrMaxAvg();

    public HealthMonitor reset() {
        currentConcurrentCallsAmount.set(0);
        maxConcurrentCallsAmount.set(0);
        avgConcurrentCallsAmount.reset();

        currentDexPriceAPICallTime.set(0);
        maxDexPriceAPICallTime.set(0);
        avgDexPriceAPICallTime.reset();

        maxFullIterationTime.set(0);
        currentFullIterationTime.set(0);
        avgFullIterationTime.reset();

        errorResponseAmount.set(0);
        callExceptionAmount.set(0);
        return this;
    }
}
