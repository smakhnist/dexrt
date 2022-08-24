package com.aa.dexrt.controller;

import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.InstrumentKey;
import com.aa.dexrt.domain.MultiDexRequestOffers;
import com.aa.dexrt.domain.MultiDexResponseOffers;
import com.aa.dexrt.service.price.service.MultiDexPriceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/dexrt/multidex")
@RequiredArgsConstructor
@Slf4j
public class MultiDexPriceController {
    private final MultiDexPriceService multiDexPriceService;

    @PostMapping(value = "/get_offers")
    public MultiDexResponseOffers getOffers(@RequestBody MultiDexRequestOffers multiDexRequestOffers) {
        InstrumentKey instrumentKey = new InstrumentKey(multiDexRequestOffers.getPair(), DexInfo.valueOf(multiDexRequestOffers.getDex()));
        return new MultiDexResponseOffers(multiDexPriceService.getOffers(instrumentKey, multiDexRequestOffers.getAmounts()));
    }
}

