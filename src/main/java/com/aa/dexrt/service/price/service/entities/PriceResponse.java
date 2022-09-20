package com.aa.dexrt.service.price.service.entities;


import java.util.List;
import java.util.Objects;

import com.aa.dexrt.api.DexOfferLevel;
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
    DexOfferLevel askPrice;
    DexOfferLevel bidPrice;
    double amount;

 
}
