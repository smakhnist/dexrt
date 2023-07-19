package com.aa.dexrt.service.price.service;


import com.aa.dexrt.domain.DexPair;

import java.util.List;

public interface IPriceUpdateListener {
    void onUpdate(long blockNumber, long updateTime);
}
