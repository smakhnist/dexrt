package com.aa.dexrt.service;

import java.util.concurrent.atomic.AtomicLong;

import com.aa.dexrt.util.CurrMaxAvg;
import lombok.Getter;
import org.checkerframework.checker.units.qual.C;
import org.springframework.stereotype.Component;

@Component
@Getter
public class HealthMonitor {
    private final AtomicLong lastDexPriceServiceUpdateTime = new AtomicLong();
    private final CurrMaxAvg dexTotalCallsPerBlock = new CurrMaxAvg();

    private final CurrMaxAvg dexCallsFromMulticall= new CurrMaxAvg();

    private final CurrMaxAvg deliveryPoolQueueSize = new CurrMaxAvg();

    private final CurrMaxAvg getPricesCallTimeMs = new CurrMaxAvg();

    private final CurrMaxAvg getBidAskPriceCallTimeMs = new CurrMaxAvg();

    private final CurrMaxAvg nodeCallTimeMs = new CurrMaxAvg();

    public HealthMonitor reset() {
        lastDexPriceServiceUpdateTime.set(0);
        dexTotalCallsPerBlock.reset();
        dexCallsFromMulticall.reset();
        nodeCallTimeMs.reset();
        getBidAskPriceCallTimeMs.reset();
        getPricesCallTimeMs.reset();
        deliveryPoolQueueSize.reset();
        return this;
    }
}
