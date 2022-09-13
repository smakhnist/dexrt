package com.aa.dexrt.controller;

import com.aa.dexrt.domain.DexArbRequestOffers;
import com.aa.dexrt.service.price.service.DexArbPriceService;
import com.aa.dexrt.service.price.service.entities.DexArbResponseOffers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dexrt/dexarb")
@RequiredArgsConstructor
@Slf4j
public class DexArbPriceController {
    private final DexArbPriceService dexArbPriceService;

    @PostMapping(value = "/get_offers")
    public DexArbResponseOffers getOffers(@RequestBody DexArbRequestOffers dexArbRequestOffers) {
        return dexArbPriceService.getOffers(dexArbRequestOffers.getPair(), dexArbRequestOffers.getTokenId(), dexArbRequestOffers.getAmount());
    }
}
