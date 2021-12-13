package com.aa.dexrt.domain;

import java.util.Date;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@NoArgsConstructor
@Builder
@ToString
public class DexPriceResponse {
    Double price;
    Date apiResponseTime;
    Date requestTime;
    String error;
    String reason;
    String version;
}
