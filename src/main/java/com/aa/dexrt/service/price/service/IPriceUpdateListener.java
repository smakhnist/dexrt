package com.aa.dexrt.service.price.service;


import com.aa.dexrt.domain.InstrumentKey;

public interface IPriceUpdateListener {
    void onInit(long blockNumber);
    void onPriceUpdateSupply(InstrumentKey instrumentKey);
    void onPriceUpdatePersistCache(InstrumentKey instrumentKey);
}
