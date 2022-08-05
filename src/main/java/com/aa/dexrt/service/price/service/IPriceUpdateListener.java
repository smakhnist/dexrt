package com.aa.dexrt.service.price.service;


import com.aa.dexrt.domain.InstrumentKey;

public interface IPriceUpdateListener {
    void onInit();
    void onPriceUpdateSupply(InstrumentKey instrumentKey);
    void onPriceUpdatePersistCache(InstrumentKey instrumentKey);
}
