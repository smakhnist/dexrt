package com.aa.dexrt.domain;

import com.aa.dexrt.api.request.StrategyType;
import lombok.AllArgsConstructor;
import lombok.Data;

@AllArgsConstructor
@Data
public class SubscriptionItem {
    private SubscriptionItemKey key;
    private StrategyType strategyType;

    public String getPair() {
        return key.getPair();
    }

    public String getDex() {
        return key.getDex();
    }

    public double getAmount() {
        return key.getAmount();
    }
}
