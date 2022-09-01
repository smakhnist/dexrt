package com.aa.dexrt.controller;

import com.aa.dexrt.domain.DexCommissions;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.service.InstrumentService;
import com.aa.dexrt.service.RTFeedPublisher;
import com.aa.dexrt.service.price.service.BlockchainPriceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/dexrt/api")
@RequiredArgsConstructor
@Slf4j
public class ApiController {

    private final InstrumentService instrumentService;
    private final BlockchainPriceService blockchainPriceService;
    private final RTFeedPublisher rtFeedPublisher;

    @GetMapping("/instruments")
    public List<Instrument> getInstruments() {
        return instrumentService.getInstrumentsExcludeCore();
    }

    @GetMapping("/dex_commissions_map")
    public Map<String, DexCommissions> getCommissionsMap() {
        return blockchainPriceService.getCommissionsMap();
    }
}
