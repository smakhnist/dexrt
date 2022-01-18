package com.aa.dexrt.controller;

import java.util.ArrayList;
import java.util.List;

import com.aa.dexrt.api.DexOfferRT;
import com.aa.dexrt.service.RTFeedPublisher;
import com.aa.dexrt.service.blockchain.BlockchainPriceService;
import com.aa.dexrt.service.blockchain.entity.DexPriceResponse;
import com.aa.dexrt.service.exception.BlockchainDataRetrievalException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dexrt/api")
@RequiredArgsConstructor
@Slf4j
public class ApiController {
    private final BlockchainPriceService blockchainPriceService;
    private final RTFeedPublisher rtFeedPublisher;

    @GetMapping("health-check")
    public boolean getHealthCheck() {
        return rtFeedPublisher.isAlive();
    }

    @GetMapping("/quote")
    public DexPriceResponse getQuote(@RequestParam("token_id") String tokenId, @RequestParam("currency_token_id") String currencyTokenId,
                               @RequestParam("amount") double amount, @RequestParam(name = "offer_side", required = false, defaultValue = "0") int offerSide,
                               @RequestParam("dex_token_id") String dexTokenId) {
        return blockchainPriceService.getPrice(tokenId, currencyTokenId, amount, offerSide, dexTokenId);
    }

    @GetMapping("/quotes")
    public List<DexPriceResponse> getQuotes(@RequestParam("token_id") String tokenId, @RequestParam("currency_token_id") String currencyTokenId,
                                      @RequestParam("amounts") List<Double> amounts,
                                      @RequestParam(name = "offer_side", required = false, defaultValue = "0") int offerSide,
                                      @RequestParam("dex_token_id") String dexTokenId) {
        List<DexPriceResponse> result = new ArrayList<>(amounts.size());
        for (Double amount : amounts) {
            try {
                DexPriceResponse dexPriceResponse = blockchainPriceService.getPrice(tokenId, currencyTokenId, amount, offerSide, dexTokenId);
                result.add(dexPriceResponse);
            }catch (BlockchainDataRetrievalException e) {
                log.error(String.format("Can't get price for amount: %s", amount), e);
            }
        }
        return result;
    }
}
