package com.aa.dexrt.service.price.service;

import com.aa.dexrt.domain.InstrumentKey;
import com.aa.dexrt.service.TokenInfoService;
import com.aa.dexrt.service.blockchain.BlockchainUtils;
import com.aa.dexrt.service.price.service.entities.BestPriceResponse;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

@Service
@AllArgsConstructor
public class CachedPriceService {
    private final Map<InstrumentKey, Map<Double, PriceResponse>> cache = new HashMap<>();
    private final BlockchainPriceService blockchainPriceService;
    private final TokenInfoService tokenInfoService;

    public void addPriceToCache(InstrumentKey instrumentKey, PriceResponse priceResponse) {
        if (priceResponse != null) {
            cache.putIfAbsent(instrumentKey, new HashMap<>());
            cache.get(instrumentKey).put(priceResponse.getAmount(), priceResponse);
        }
    }

    public BestPriceResponse getAskPrice(InstrumentKey instrumentKey, String tokenTo, String tokenFrom, double amount) {
        PriceResponse priceResponse = getPriceFromCache(instrumentKey, amount);
        if (priceResponse != null) {
            return new BestPriceResponse(priceResponse.getAskPath(), priceResponse.getAskPrice());
        } else {
            return blockchainPriceService.bestAskPrice(tokenTo, tokenFrom, amount, getAmountWei(amount, tokenFrom), instrumentKey.getDex());
        }
    }

    public BestPriceResponse getBidPrice(InstrumentKey instrumentKey, String tokenTo, String tokenFrom, double amount) {
        PriceResponse priceResponse = getPriceFromCache(instrumentKey, amount);
        if (priceResponse != null) {
            return new BestPriceResponse(priceResponse.getBidPath(), priceResponse.getBidPrice());
        } else {
            return blockchainPriceService.bestBidPrice(tokenTo, tokenFrom, amount, getAmountWei(amount, tokenFrom), instrumentKey.getDex());
        }
    }

    private PriceResponse getPriceFromCache(InstrumentKey instrumentKey, double amount) {
        if (cache.containsKey(instrumentKey) && cache.get(instrumentKey).containsKey(amount)) {
            return cache.get(instrumentKey).get(amount);
        }else {
            return null;
        }
    }

    private BigInteger getAmountWei(double amount, String tokenId) {
        int decimalsFrom = tokenInfoService.getTokenInfo(tokenId).getDecimals();
        return BlockchainUtils.toWei(amount, decimalsFrom);
    }
}
