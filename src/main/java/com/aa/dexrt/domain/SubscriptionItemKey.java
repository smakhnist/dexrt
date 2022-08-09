package com.aa.dexrt.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

@Data
@AllArgsConstructor
@Builder
public class SubscriptionItemKey {
    private String pair;
    private String dex;
    private double amount;
}
