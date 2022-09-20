package com.aa.dexrt.domain;

import com.aa.dexrt.api.DexOfferLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.Map;

@Data
@AllArgsConstructor
@NoArgsConstructor
@ToString
public class MultiDexResponseOffers {
    Map<Double, DexOfferLevel> bidLevels;
    Map<Double, DexOfferLevel> askLevels;
}
