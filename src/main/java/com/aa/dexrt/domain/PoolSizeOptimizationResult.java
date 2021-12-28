package com.aa.dexrt.domain;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;

@Data
public class PoolSizeOptimizationResult {
    private int minItemsAmount;
    private int maxItemsAmount;
    private long minTime;
    private long maxTime;
    private long averageTime;
    private int callExceptionAmount;
    private List<Long> executionTime;

    public PoolSizeOptimizationResult(int itemsAmount) {
        this.minItemsAmount = itemsAmount;
        this.maxItemsAmount = itemsAmount;
    }
}
