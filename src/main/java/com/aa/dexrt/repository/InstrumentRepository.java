package com.aa.dexrt.repository;


import java.util.List;
import java.util.Set;

import com.aa.dexrt.domain.Dex;
import com.aa.dexrt.domain.Instrument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface InstrumentRepository extends MongoRepository<Instrument, String> {
    List<Instrument> findAllByPairInAndDexIs(Set<String> pair, Dex dex);
}
