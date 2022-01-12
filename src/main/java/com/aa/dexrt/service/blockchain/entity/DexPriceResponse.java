package com.aa.dexrt.service.blockchain.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class DexPriceResponse {
    long time;
    Double askPrice;
    Double bidPrice;
    double amount;
    long requestTime;
}
