package com.aa.dexrt.spring.property;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PropertyRepository extends MongoRepository<Property, String> {
    Optional<Property> findOneByKey(String key);
}
