package com.aa.dexrt.repository;


import com.aa.dexrt.domain.Instrument;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface InstrumentRepository extends MongoRepository<Instrument, String> {

}
