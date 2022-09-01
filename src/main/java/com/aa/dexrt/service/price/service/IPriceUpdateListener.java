package com.aa.dexrt.service.price.service;


import com.aa.dexrt.domain.DexPair;

import java.util.List;

public interface IPriceUpdateListener {
    void onUpdate(DexPair dexPair);
    void onUpdateCompleted(List<DexPair> updated, long blockNumber);
}
