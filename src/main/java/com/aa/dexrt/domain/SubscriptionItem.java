package com.aa.dexrt.domain;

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
}
