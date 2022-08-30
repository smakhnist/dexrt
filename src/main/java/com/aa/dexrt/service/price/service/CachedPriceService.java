package com.aa.dexrt.service.price.service;

import com.aa.dexrt.domain.DexPair;
import com.aa.dexrt.service.TokenInfoService;
import com.aa.dexrt.service.blockchain.BlockchainUtils;
import com.aa.dexrt.service.price.service.entities.BestPriceResponse;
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
import java.util.stream.Collectors;

@Service
@AllArgsConstructor
public class CachedPriceService {

    private final Map<String, Map<String, Map<Double, BestPriceResponse>>> askCache = new HashMap<>(); // pair -> dex -> amount -> price
    private final Map<String, Map<String, Map<Double, BestPriceResponse>>> bidCache = new HashMap<>();

    private final BlockchainPriceService blockchainPriceService;
    private final TokenInfoService tokenInfoService;

    public void addPriceToCache(DexPair dexPair, PriceResponse priceResponse) {
        if (priceResponse != null) {
            addAskPriceToCache(dexPair, priceResponse.getAskPrice(), priceResponse.getAmount());
            addBidPriceToCache(dexPair, priceResponse.getBidPrice(), priceResponse.getAmount());
        }
    }

    public BestPriceResponse getAskPrice(DexPair dexPair, String tokenTo, String tokenFrom, double amount) {
        BestPriceResponse bestPriceResponse = getAskFromCacheByInstrumentKey(dexPair, amount);
        if (bestPriceResponse != null) {
            return bestPriceResponse;
        } else {
            return blockchainPriceService.bestAskPrice(tokenTo, tokenFrom, amount, getAmountWei(amount, tokenFrom), dexPair.getDex());
        }
    }

    public BestPriceResponse getBidPrice(DexPair dexPair, String tokenTo, String tokenFrom, double amount) {
        BestPriceResponse bestPriceResponse = getBidFromCacheByInstrumentKey(dexPair, amount);
        if (bestPriceResponse != null) {
            return bestPriceResponse;
        } else {
            return blockchainPriceService.bestBidPrice(tokenTo, tokenFrom, amount, getAmountWei(amount, tokenFrom), dexPair.getDex());
        }
    }

    private BestPriceResponse getBidFromCacheByInstrumentKey(DexPair dexPair, double amount) {
        if (bidCache.containsKey(dexPair.getPair()) && bidCache.get(dexPair.getPair()).containsKey(dexPair.getDex().name())) {
            return bidCache.get(dexPair.getPair()).get(dexPair.getDex().name()).get(amount);
        }else {
            return null;
        }
    }
    private BestPriceResponse getAskFromCacheByInstrumentKey(DexPair dexPair, double amount) {
        if (askCache.containsKey(dexPair.getPair()) && askCache.get(dexPair.getPair()).containsKey(dexPair.getDex().name())) {
            return askCache.get(dexPair.getPair()).get(dexPair.getDex().name()).get(amount);
        }else {
            return null;
        }
    }

    public Map<Double, BestPriceResponse> getBestAsksForPair(String pair) {
        return getBestPricesForPair(pair, askCache, true);
    }

    public Map<Double, BestPriceResponse> getBestBidsForPair(String pair) {
        return getBestPricesForPair(pair, bidCache, false);
    }

    public Map<Double, BestPriceResponse> getBestPricesForPair(String pair,
                                                               Map<String, Map<String, Map<Double, BestPriceResponse>>> cache,
                                                               boolean ascSort) {
        Map<Double, BestPriceResponse> result = new HashMap<>();
        if (cache.containsKey(pair)) {
            for (Map.Entry<String, Map<Double, BestPriceResponse>> dexPricesEntry : cache.get(pair).entrySet()) {
                Map<Double, List<BestPriceResponse>> allDexPrices = new HashMap<>();
                if (!CollectionUtils.isEmpty(dexPricesEntry.getValue())) {
                    for (Map.Entry<Double, BestPriceResponse> entry : dexPricesEntry.getValue().entrySet()) {
                        allDexPrices.putIfAbsent(entry.getKey(), new ArrayList<>());
                        allDexPrices.get(entry.getKey()).add(entry.getValue());
                    }

                    for (Map.Entry<Double, List<BestPriceResponse>> allPrices : allDexPrices.entrySet()) {
                        List<BestPriceResponse> sortedPrices = allPrices.getValue().stream().
                                sorted(Comparator.comparingDouble(BestPriceResponse::getBestPrice)).collect(Collectors.toList());

                        BestPriceResponse bestPriceResponse = ascSort ? sortedPrices.get(0) : sortedPrices.get(sortedPrices.size() - 1);
                        result.put(allPrices.getKey(), bestPriceResponse);
                    }
                }
            }
        }
        return result;
    }

    private void addAskPriceToCache(DexPair dexPair, BestPriceResponse bestPriceResponse, double amount) {
        if (bestPriceResponse != null) {
            askCache.putIfAbsent(dexPair.getPair(), new HashMap<>());
            askCache.get(dexPair.getPair()).putIfAbsent(dexPair.getDex().name(), new HashMap<>());
            askCache.get(dexPair.getPair()).get(dexPair.getDex().name()).put(amount, bestPriceResponse);
        }
    }

    private void addBidPriceToCache(DexPair dexPair, BestPriceResponse bestPriceResponse, double amount) {
        if (bestPriceResponse != null) {
            bidCache.putIfAbsent(dexPair.getPair(), new HashMap<>());
            bidCache.get(dexPair.getPair()).putIfAbsent(dexPair.getDex().name(), new HashMap<>());
            bidCache.get(dexPair.getPair()).get(dexPair.getDex().name()).put(amount, bestPriceResponse);
        }
    }


    private BigInteger getAmountWei(double amount, String tokenId) {
        int decimalsFrom = tokenInfoService.getTokenInfo(tokenId).getDecimals();
        return BlockchainUtils.toWei(amount, decimalsFrom);
    }
}
