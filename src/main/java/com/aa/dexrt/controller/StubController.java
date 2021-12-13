package com.aa.dexrt.controller;

import javax.sound.midi.Instrument;

import com.aa.dexrt.domain.DexPriceResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController("/dexrt/stub")
public class StubController {
    @GetMapping("/price")
    public DexPriceResponse getStubPrice(Instrument instrument, double size, boolean isAsk) {
        return DexPriceResponse.builder()
                .price((double)instrument.hashCode())
                .build();
    }
}
