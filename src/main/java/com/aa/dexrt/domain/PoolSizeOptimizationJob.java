package com.aa.dexrt.domain;

import java.util.List;

import lombok.Data;
import org.springframework.data.annotation.Id;

@Data
public class PoolSizeOptimizationJob {
    @Id
    private String id;
    private int poolSize;
    private int iterationsAmount;
    private Status status;
    private PoolSizeOptimizationResult poolSizeOptimizationResult;

    public PoolSizeOptimizationJob(int poolSize, int iterationsAmount) {
        this.poolSize = poolSize;
        this.iterationsAmount = iterationsAmount;
        this.status = Status.DRAFT;
    }

    public enum Status {
        DRAFT,
        PENDING,
        IN_PROGRESS,
        STOPPED,
        FINISHED;
    }
}
