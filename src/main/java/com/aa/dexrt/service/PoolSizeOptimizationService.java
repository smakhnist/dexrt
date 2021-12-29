package com.aa.dexrt.service;

import java.util.List;
import java.util.Optional;

import com.aa.dexrt.domain.PoolSizeOptimizationJob;
import com.aa.dexrt.repository.PoolSizeOptimizationJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class PoolSizeOptimizationService {
    private final PoolSizeOptimizationJobRepository poolSizeOptimizationJobRepository;

    private long lastLookupTime = System.currentTimeMillis();

    public PoolSizeOptimizationJob save(PoolSizeOptimizationJob poolSizeOptimizationJob) {
        return poolSizeOptimizationJobRepository.save(poolSizeOptimizationJob);
    }

    public Optional<PoolSizeOptimizationJob> peakPendingJob() {
        if (System.currentTimeMillis() - lastLookupTime > 10000) { // trigger database not frequently than 10 seconds
            lastLookupTime = System.currentTimeMillis();
            try {
                List<PoolSizeOptimizationJob> allPending = poolSizeOptimizationJobRepository.findByStatus(PoolSizeOptimizationJob.Status.PENDING);
                return !allPending.isEmpty() ? Optional.of(allPending.get(0)) : Optional.empty();
            } catch (Exception e){
                log.error("", e);
                return Optional.empty();
            }
        } else {
            return Optional.empty();
        }
    }
}
