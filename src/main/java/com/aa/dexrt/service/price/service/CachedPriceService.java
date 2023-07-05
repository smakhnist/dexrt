package com.aa.dexrt.service.price.service;

import com.aa.dexrt.api.DexOfferLevel;
import com.aa.dexrt.domain.DexPair;
import com.aa.dexrt.service.TokenInfoService;
import com.aa.dexrt.service.blockchain.BlockchainUtils;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
@AllArgsConstructor
public class CachedPriceService {

    private final Map<String, Map<String, Map<Double, DexOfferLevel>>> askCache = new ConcurrentHashMap<>(); // pair -> dex -> amount -> price
    private final Map<String, Map<String, Map<Double, DexOfferLevel>>> bidCache = new ConcurrentHashMap<>();

    private final BlockchainPriceService blockchainPriceService;
    private final TokenInfoService tokenInfoService;

    public void addPricesToCache(Map<DexPair, Map<Double, PriceResponse>> pricesMap) {
        for (Map.Entry<DexPair, Map<Double, PriceResponse>> entry : pricesMap.entrySet()) {
            for (PriceResponse priceResponse : entry.getValue().values()) {
                addPriceToCache(entry.getKey(), priceResponse);
            }
        }
    }

    public void addPriceToCache(DexPair dexPair, PriceResponse priceResponse) {
        if (priceResponse != null) {
            addAskPriceToCache(dexPair, priceResponse.getAskPrice(), priceResponse.getAmount());
            addBidPriceToCache(dexPair, priceResponse.getBidPrice(), priceResponse.getAmount());
        }
    }

    public DexOfferLevel getAskPrice(DexPair dexPair, String tokenTo, String tokenFrom, double amount) {
        DexOfferLevel bestPriceResponse = getAskFromCacheByInstrumentKey(dexPair, amount);
        if (bestPriceResponse != null) {
            return bestPriceResponse;
        } else {
            return blockchainPriceService.bestAskPrice(tokenTo, tokenFrom, amount, getAmountWei(amount, tokenFrom), dexPair);
        }
    }

    public DexOfferLevel getBidPrice(DexPair dexPair, String tokenTo, String tokenFrom, double amount) {
        DexOfferLevel bestPriceResponse = getBidFromCacheByInstrumentKey(dexPair, amount);
        if (bestPriceResponse != null) {
            return bestPriceResponse;
        } else {
            return blockchainPriceService.bestBidPrice(tokenTo, tokenFrom, amount, getAmountWei(amount, tokenFrom), dexPair);
        }
    }

    private DexOfferLevel getBidFromCacheByInstrumentKey(DexPair dexPair, double amount) {
        if (bidCache.containsKey(dexPair.getPair()) && bidCache.get(dexPair.getPair()).containsKey(dexPair.getDex().name())) {
            return bidCache.get(dexPair.getPair()).get(dexPair.getDex().name()).get(amount);
        }else {
            return null;
        }
    }
    private DexOfferLevel getAskFromCacheByInstrumentKey(DexPair dexPair, double amount) {
        if (askCache.containsKey(dexPair.getPair()) && askCache.get(dexPair.getPair()).containsKey(dexPair.getDex().name())) {
            return askCache.get(dexPair.getPair()).get(dexPair.getDex().name()).get(amount);
        }else {
            return null;
        }
    }

    public Map<Double, DexOfferLevel> getBestAsksForPair(String pair) {
        return getBestPricesForPair(pair, askCache, true);
    }

    public Map<Double, DexOfferLevel> getBestBidsForPair(String pair) {
        return getBestPricesForPair(pair, bidCache, false);
    }

    public Map<Double, DexOfferLevel> getBestPricesForPair(String pair,
                                                               Map<String, Map<String, Map<Double, DexOfferLevel>>> cache,
                                                               boolean ascSort) {
        Map<Double, DexOfferLevel> result = new HashMap<>();
        Map<Double, List<DexOfferLevel>> allDexPrices = new HashMap<>();
        if (cache.containsKey(pair)) {
            for (Map.Entry<String, Map<Double, DexOfferLevel>> dexPricesEntry : cache.get(pair).entrySet()) {
                if (!CollectionUtils.isEmpty(dexPricesEntry.getValue())) {
                    for (Map.Entry<Double, DexOfferLevel> entry : dexPricesEntry.getValue().entrySet()) {
                        allDexPrices.putIfAbsent(entry.getKey(), new ArrayList<>());
                        allDexPrices.get(entry.getKey()).add(entry.getValue());
                    }
                }
            }

            for (Map.Entry<Double, List<DexOfferLevel>> allPrices : allDexPrices.entrySet()) {
                List<DexOfferLevel> sortedPrices = allPrices.getValue().stream().
                        sorted(Comparator.comparingDouble(DexOfferLevel::getPrice)).collect(Collectors.toList());

                DexOfferLevel bestPriceResponse = ascSort ? sortedPrices.get(0) : sortedPrices.get(sortedPrices.size() - 1);
                result.put(allPrices.getKey(), bestPriceResponse);
            }
        }
        return result;
    }


    public void removePairFromCache(String pair, double amount) {
        removePairFromCache(pair, amount, askCache);
        removePairFromCache(pair, amount, bidCache);
    }

    private void removePairFromCache(String pair, double amount, Map<String, Map<String, Map<Double, DexOfferLevel>>> cache) {
        if (cache.containsKey(pair)) {
            for (Map.Entry<String, Map<Double, DexOfferLevel>> dexPricesEntry : cache.get(pair).entrySet()) {
                dexPricesEntry.getValue().remove(amount);
            }
        }
    }

    private void addAskPriceToCache(DexPair dexPair, DexOfferLevel bestPriceResponse, double amount) {
        if (bestPriceResponse != null) {
            askCache.putIfAbsent(dexPair.getPair(), new ConcurrentHashMap<>());
            askCache.get(dexPair.getPair()).putIfAbsent(dexPair.getDex().name(), new ConcurrentHashMap<>());
            askCache.get(dexPair.getPair()).get(dexPair.getDex().name()).put(amount, bestPriceResponse);
        }
    }

    private void addBidPriceToCache(DexPair dexPair, DexOfferLevel bestPriceResponse, double amount) {
        if (bestPriceResponse != null) {
            bidCache.putIfAbsent(dexPair.getPair(), new ConcurrentHashMap<>());
            bidCache.get(dexPair.getPair()).putIfAbsent(dexPair.getDex().name(), new ConcurrentHashMap<>());
            bidCache.get(dexPair.getPair()).get(dexPair.getDex().name()).put(amount, bestPriceResponse);
        }
    }


    private BigInteger getAmountWei(double amount, String tokenId) {
        int decimalsFrom = tokenInfoService.getTokenInfo(tokenId).getDecimals();
        return BlockchainUtils.toWei(amount, decimalsFrom);
    }
}
