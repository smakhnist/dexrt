package com.aa.dexrt.service.price.service;

import com.aa.dexrt.api.IDexOfferLevel;
import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.DexPair;
import com.aa.dexrt.domain.InstrumentUtil;
import com.aa.dexrt.domain.MultiDexResponseOffers;
import com.aa.dexrt.service.price.service.entities.BestPriceResponse;
import com.aa.dexrt.service.price.service.entities.DexPathItem;
import com.aa.dexrt.api.MultiDexOfferLevel;
import com.aa.dexrt.util.Tuple;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@AllArgsConstructor
public class MultiDexPriceService {

    private final CachedPriceService cachedPriceService;
    private final Map<Tuple<String, String>, List<List<DexPathItem>>> pathCache = new ConcurrentHashMap<>();

    public MultiDexResponseOffers getOffers(String pair, String tokenId, double amount) {
        String quote = InstrumentUtil.getQuoteCurrency(pair);
        String base = InstrumentUtil.getBaseCurrency(pair, quote);
        String quoteTokenId = ConfigurationConstants.QUOTE_CURRENCY_TOKENS.get(quote);


        List<List<DexPathItem>> paths = buildMultiDexPaths(quote, quoteTokenId, base, tokenId);
        Map<Double, MultiDexOfferLevel> bidLevels = new HashMap<>();
        Map<Double, MultiDexOfferLevel> askLevels = new HashMap<>();

        bidLevels.put(amount, getBestBid(paths, amount));
        askLevels.put(amount, getBestAsk(paths, amount));

        return new MultiDexResponseOffers(bidLevels, askLevels);
    }

    private MultiDexOfferLevel getBestBid(List<List<DexPathItem>> paths, double amount) {
        double bestBidPrice = Double.NEGATIVE_INFINITY;
        List<DexPathItem> bestPath = null;

        for (List<DexPathItem> dexPathItems : paths) {
            double currentAmount = amount;
            int i = 0;
            List<DexPathItem> bidPath = new ArrayList<>();
            for (; i < dexPathItems.size(); i++) {
                DexPathItem dexPathItem = dexPathItems.get(i);
                BestPriceResponse bestPriceResponse = cachedPriceService.getBidPrice(dexPathItem.getDexPair(), dexPathItem.getTokenTo(), dexPathItem.getTokenFrom(), currentAmount);

                if (bestPriceResponse == null) {
                    break;
                }
                currentAmount = currentAmount / bestPriceResponse.getBestPrice();
                bidPath.add(dexPathItem.cloneWithTokensPath(bestPriceResponse.getBestPath()));
            }

            if (i >= dexPathItems.size()) { // if all path completed
                double price = amount / currentAmount;
                if (price > bestBidPrice) {
                    bestBidPrice = price;
                    bestPath = bidPath;
                }
            }
        }

        if (bestPath == null) {
            return null;
        }
        Collections.reverse(bestPath);

        return new MultiDexOfferLevel(amount, bestBidPrice, bestPath);
    }


    private MultiDexOfferLevel getBestAsk(List<List<DexPathItem>> paths, double amount) {
        double bestAskPrice = Double.POSITIVE_INFINITY;
        List<DexPathItem> bestPath = null;

        for (List<DexPathItem> dexPathItems : paths) {
            double currentAmount = amount;
            List<DexPathItem> askPath = new ArrayList<>();
            int i = 0;
            for (; i < dexPathItems.size(); i++) {
                DexPathItem dexPathItem = dexPathItems.get(i);
                BestPriceResponse bestPriceResponse = cachedPriceService.getAskPrice(dexPathItem.getDexPair(), dexPathItem.getTokenTo(), dexPathItem.getTokenFrom(), currentAmount);

                if (bestPriceResponse == null) {
                    break;
                };
                currentAmount = currentAmount / bestPriceResponse.getBestPrice();
                askPath.add(dexPathItem.cloneWithTokensPath(bestPriceResponse.getBestPath()));
            }

            if (i >= dexPathItems.size()) { // if all path completed
                double price = amount / currentAmount;
                if (price < bestAskPrice) {
                    bestAskPrice = price;
                    bestPath = askPath;
                }
            }
        }
        if (bestPath == null) {
            return null;
        }

        return new MultiDexOfferLevel(amount, bestAskPrice, bestPath);
    }

    private List<List<DexPathItem>> buildMultiDexPaths(String coinFrom, String tokenFrom, String coinTo, String tokenTo) {
        List<List<DexPathItem>> cacheValue;
        Tuple<String, String> tuple = new Tuple<>(coinFrom, coinTo);

        if ((cacheValue = pathCache.get(tuple)) == null) {
            List<List<DexPathItem>> result = new ArrayList<>();
            for (Map.Entry<String, String> currencyEntry : ConfigurationConstants.QUOTE_CURRENCY_TOKENS.entrySet()) {
                for (DexPathItem dexPathFirstLevel : buildFromToPaths(coinFrom, tokenFrom, currencyEntry.getKey(), currencyEntry.getValue())) {
                    for (DexPathItem dexPathSecondLevel : buildFromToPaths(currencyEntry.getKey(), currencyEntry.getValue(), coinTo, tokenTo)) {
                        List<DexPathItem> dexPathItems = new ArrayList<>();
                        dexPathItems.add(dexPathFirstLevel);
                        dexPathItems.add(dexPathSecondLevel);
                        result.add(dexPathItems);
                    }
                }

            }
            pathCache.put(tuple, result);
            return result;
        } else {
            return cacheValue;
        }
    }

    private List<DexPathItem> buildFromToPaths(String coinFrom, String tokenFrom, String coinTo, String tokenTo) {
        if (!coinFrom.equals(coinTo)) {
            List<DexPathItem> dexPathItems = new ArrayList<>();

            for (DexInfo dexInfo : DexInfo.values()) {
                DexPair dexPair = new DexPair(coinTo + coinFrom, dexInfo);
                DexPathItem dexPathItem = new DexPathItem();
                dexPathItem.setDex(dexInfo);
                dexPathItem.setTokenFrom(tokenFrom);
                dexPathItem.setTokenTo(tokenTo);
                dexPathItem.setDexPair(dexPair);
                dexPathItems.add(dexPathItem);
            }
            return dexPathItems;
        } else {
            return new ArrayList<>();
        }
    }
}
