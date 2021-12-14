package com.aa.dexrt.domain;

import java.util.Date;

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
    Double price;
    boolean isAsk;
    long apiResponseTime;
    long requestTime;
    String error;
    String reason;
    String version;
}
