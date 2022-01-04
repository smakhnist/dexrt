package com.aa.dexrt.domain;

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
    Double askPrice;
    Double bidPrice;
    long apiResponseTime;
    long requestTime;
    String error;
    String reason;
    String version;
}
