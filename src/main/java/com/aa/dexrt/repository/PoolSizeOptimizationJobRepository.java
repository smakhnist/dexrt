package com.aa.dexrt.repository;

import java.util.List;

import com.aa.dexrt.domain.PoolSizeOptimizationJob;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PoolSizeOptimizationJobRepository extends MongoRepository<PoolSizeOptimizationJob, String> {
    List<PoolSizeOptimizationJob> findByStatus(PoolSizeOptimizationJob.Status status);
}
