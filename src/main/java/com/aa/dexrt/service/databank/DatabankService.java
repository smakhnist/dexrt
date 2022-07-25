package com.aa.dexrt.service.databank;

import com.aa.dexrt.service.databank.dto.DatabankQuote;

public interface DatabankService {
    DatabankQuote lastQuote(String instrument);
    void subscribe(IDatabankPriceUpdateListener iDatabankPriceUpdateListener);
    void stop();
}

