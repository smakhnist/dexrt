package com.aa.dexrt.service.price.service;


import com.aa.dexrt.domain.InstrumentKey;

public interface IPriceUpdateListener {
    void onUpdate(InstrumentKey instrumentKey, long blockNumber);
}
