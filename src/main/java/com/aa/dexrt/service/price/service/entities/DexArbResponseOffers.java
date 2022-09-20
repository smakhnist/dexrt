package com.aa.dexrt.service.price.service.entities;

import com.aa.dexrt.api.DexOfferLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@ToString
public class DexArbResponseOffers {
    List<DexOfferLevel> offers;
}
