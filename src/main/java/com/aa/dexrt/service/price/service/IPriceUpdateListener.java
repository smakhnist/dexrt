package com.aa.dexrt.service.price.service;


import com.aa.dexrt.domain.InstrumentKey;

public interface IPriceUpdateListener {
    void onInit();
    void onUpdatePriority(InstrumentKey instrumentKey, long blockNumber);
    void onUpdateSecondary(InstrumentKey instrumentKey, long blockNumber);
}
