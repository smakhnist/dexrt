package com.aa.dexrt.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;


@Data
@AllArgsConstructor
@NoArgsConstructor
@ToString
public class MultiDexRequestOffers {
    String pair;
    String tokenId;
    double amount;
}
