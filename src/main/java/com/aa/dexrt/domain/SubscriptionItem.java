package com.aa.dexrt.domain;

import com.aa.dexrt.api.request.StrategyType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

@AllArgsConstructor
@Data
@Builder
public class SubscriptionItem {
    private String pair;
    private String dex;
    private double amount;
    private StrategyType strategyType;
}
