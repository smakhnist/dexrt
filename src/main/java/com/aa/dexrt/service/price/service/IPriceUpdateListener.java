package com.aa.dexrt.service.price.service;


import com.aa.dexrt.domain.DexPair;

public interface IPriceUpdateListener {
    void onUpdate(DexPair dexPair);
    void onUpdateCompleted(long blockNumber);
}
