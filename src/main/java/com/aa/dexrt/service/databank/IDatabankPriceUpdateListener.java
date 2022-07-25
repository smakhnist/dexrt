package com.aa.dexrt.service.databank;

import com.aa.dexrt.service.databank.dto.DatabankQuote;

public interface IDatabankPriceUpdateListener {
    void onPriceUpdate(String pair, DatabankQuote databankQuote);
}
