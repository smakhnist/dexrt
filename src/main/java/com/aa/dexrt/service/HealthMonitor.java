package com.aa.dexrt.service;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import com.aa.dexrt.util.AtomicAverage;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Component;

@Component
@Getter
public class HealthMonitor {
    private final AtomicLong currentDexPriceAPICallTime = new AtomicLong();
    private final AtomicLong maxDexPriceAPICallTime = new AtomicLong();
    private final AtomicAverage avgDexPriceAPICallTime = new AtomicAverage();

    private final AtomicLong maxFullIterationTime = new AtomicLong();
    private final AtomicLong currentFullIterationTime = new AtomicLong();
    private final AtomicAverage avgFullIterationTime = new AtomicAverage();

    private final AtomicLong errorResponseAmount = new AtomicLong();

    private final AtomicInteger activeSessions = new AtomicInteger();
    @Setter
    private int subscriptionItems;
}
