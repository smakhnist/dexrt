package com.aa.dexrt.domain;

import com.aa.dexrt.api.MultiDexOfferLevel;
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
    Map<Double, MultiDexOfferLevel> bidLevels;
    Map<Double, MultiDexOfferLevel> askLevels;
}
