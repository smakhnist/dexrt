package com.aa.dexrt.service.publisher.predicates;

import com.aa.dexrt.service.databank.dto.DatabankQuote;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import org.springframework.stereotype.Component;

@Component
public class DexArbPredicate {
    public boolean testPopulate(PriceResponse priceResponse){
        return priceResponse.getAskPrice() < priceResponse.getBidPrice(); // yes, we want negative spread
    }
}
