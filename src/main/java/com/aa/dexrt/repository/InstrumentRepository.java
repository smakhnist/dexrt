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
    /*

    default List<Instrument> findAllByPairInAndDexIs(Set<String> pair, Dex dex){
        return List.of(
                new Instrument("id1", "ADABUSD", "tokenId1", Dex.PANCAKESWAP),
                new Instrument("id2", "ADABNB", "tokenId2", Dex.PANCAKESWAP),
                new Instrument("id3", "SOLBUSD", "tokenId3", Dex.PANCAKESWAP),
                new Instrument("id4", "SOLBNB", "tokenId4", Dex.PANCAKESWAP)
                );
    }

     */

}
