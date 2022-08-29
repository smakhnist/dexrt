package com.aa.dexrt.service.price.service.entities;


import java.util.List;
import java.util.Objects;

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
public class PriceResponse {
    BestPriceResponse askPrice;
    BestPriceResponse bidPrice;
    double amount;

 
}
