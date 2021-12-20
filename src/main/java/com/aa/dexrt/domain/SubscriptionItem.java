package com.aa.dexrt.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;

@AllArgsConstructor
@Data
@Builder
public class SubscriptionItem {
    private String pair;
    private boolean isAsk;
    private String tokenId;
    private double amount;
    private String quoteCurrencyTokenId;
    private String dexTokenId;
}
