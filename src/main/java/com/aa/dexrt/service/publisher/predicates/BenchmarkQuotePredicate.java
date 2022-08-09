package com.aa.dexrt.service.publisher.predicates;

import com.aa.dexrt.service.databank.dto.DatabankQuote;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import org.springframework.stereotype.Component;

@Component
public class BenchmarkQuotePredicate {
    public boolean testPopulate(PriceResponse priceResponse, DatabankQuote databankQuote){
        return priceResponse.getAskPrice() < databankQuote.getBid();
    }
}
