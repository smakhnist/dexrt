package com.aa.dexrt.domain;

import com.aa.dexrt.service.price.service.entities.MultiDexOfferLevel;
import com.fasterxml.jackson.annotation.JsonProperty;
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
    Map<Double, MultiDexOfferLevel> offers;
}
