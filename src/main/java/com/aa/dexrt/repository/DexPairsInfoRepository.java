package com.aa.dexrt.repository;

import com.aa.dexrt.domain.DexPairInfo;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface DexPairsInfoRepository extends MongoRepository<DexPairInfo, String> {
}
