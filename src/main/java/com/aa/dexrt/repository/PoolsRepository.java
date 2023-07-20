package com.aa.dexrt.repository;

import com.aa.dexrt.service.price.service.entities.Pool;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface PoolsRepository extends MongoRepository<Pool, String> {
}
