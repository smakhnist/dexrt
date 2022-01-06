package com.aa.dexrt.controller;

import com.aa.dexrt.domain.PoolSizeOptimizationJob;
import com.aa.dexrt.service.PoolSizeOptimizationService;
import com.aa.dexrt.service.RTFeedPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dexrt/optimization")
@RequiredArgsConstructor
public class OptimizationController {
    private final RTFeedPublisher rtFeedPublisher;
    private final PoolSizeOptimizationService optimizationService;

    @PostMapping("/stop-optimization")
    public String stopOptimization() {
        if (rtFeedPublisher.stopActiveOptimization()) {
            return "Stop optimization executed";
        } else {
            return "There is no running pool optimization process";
        }
    }

    @PostMapping("/start-optimization")
    public PoolSizeOptimizationJob startOptimizationJob(@RequestParam int poolSize, @RequestParam(required = false, defaultValue = "10") int iterationsAmount) {
        PoolSizeOptimizationJob job = new PoolSizeOptimizationJob(poolSize, iterationsAmount);
        job.setStatus(PoolSizeOptimizationJob.Status.PENDING);
        return optimizationService.save(job);
    }
}
