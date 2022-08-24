package com.aa.dexrt.service.price.service;

import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.InstrumentKey;
import com.aa.dexrt.service.InstrumentService;
import com.aa.dexrt.service.TokenInfoService;
import com.aa.dexrt.service.blockchain.BlockchainUtils;
import com.aa.dexrt.service.price.service.entities.BestPriceResponse;
import com.aa.dexrt.service.price.service.entities.DexPathItem;
import com.aa.dexrt.service.price.service.entities.MultiDexBestPriceResponse;
import com.aa.dexrt.service.price.service.entities.MultiDexOfferLevel;
import com.aa.dexrt.util.Tuple;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@AllArgsConstructor
public class MultiDexPriceService {

    private final BlockchainPriceService blockchainPriceService;
    private final TokenInfoService tokenInfoService;
    private final InstrumentService instrumentService;
    private final Map<Tuple<String, String>, List<List<DexPathItem>>> pathCache = new ConcurrentHashMap<>();

    public Map<Double, MultiDexOfferLevel> getOffers(InstrumentKey instrumentKey, List<Double> amounts) {
        Map<Double, MultiDexOfferLevel> offers = new HashMap<>();
        Instrument instrument = instrumentService.getInstrumentByKey(instrumentKey);
        String currencyTokenId = ConfigurationConstants.QUOTE_CURRENCY_TOKENS.get(instrument.getQuoteCurrency());

        List<List<DexPathItem>> paths = buildMultiDexPaths(instrument.getQuoteCurrency(), currencyTokenId, instrument.getBaseCurrency(), instrument.getPrimaryDexTokenId());

        for (Double amount : amounts) {
            MultiDexBestPriceResponse bestAskPrice = getBestAsk(paths, amount);
            MultiDexBestPriceResponse bestBidPrice = getBestBid(paths, amount);
            if (bestAskPrice != null && bestBidPrice != null) {
                MultiDexOfferLevel multiDexOfferLevel = new MultiDexOfferLevel(amount,
                        bestBidPrice.getBestPrice(),
                        bestAskPrice.getBestPrice(),
                        bestBidPrice.getBestPath(),
                        bestAskPrice.getBestPath());
                offers.put(amount, multiDexOfferLevel);
            }
        }
        return offers;
    }

    private MultiDexBestPriceResponse getBestBid(List<List<DexPathItem>> paths, double amount) {
        double bestBidPrice = Double.NEGATIVE_INFINITY;
        List<DexPathItem> bestPath = null;

        for (List<DexPathItem> dexPathItems : paths) {
            double currentAmount = amount;
            int i = 0;
            List<DexPathItem> bidPath = new ArrayList<>();
            for (; i < dexPathItems.size(); i++) {
                DexPathItem dexPathItem = dexPathItems.get(i);
                BestPriceResponse bestPriceResponse = blockchainPriceService.bestBidPrice(dexPathItem.getTokenTo(), dexPathItem.getTokenFrom(), currentAmount, getAmountWei(currentAmount, dexPathItem.getTokenFrom()), dexPathItem.getDex());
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

        return new MultiDexBestPriceResponse(bestPath, bestBidPrice);
    }


    private MultiDexBestPriceResponse getBestAsk(List<List<DexPathItem>> paths, double amount) {
        double bestAskPrice = Double.POSITIVE_INFINITY;
        List<DexPathItem> bestPath = null;

        for (List<DexPathItem> dexPathItems : paths) {
            double currentAmount = amount;
            List<DexPathItem> askPath = new ArrayList<>();
            int i = 0;
            for (; i < dexPathItems.size(); i++) {
                DexPathItem dexPathItem = dexPathItems.get(i);
                BestPriceResponse bestPriceResponse = blockchainPriceService.bestAskPrice(dexPathItem.getTokenTo(), dexPathItem.getTokenFrom(), currentAmount, getAmountWei(currentAmount, dexPathItem.getTokenFrom()), dexPathItem.getDex());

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

        return new MultiDexBestPriceResponse(bestPath, bestAskPrice);
    }

    private BigInteger getAmountWei(double amount, String tokenId) {
        int decimalsFrom = tokenInfoService.getTokenInfo(tokenId).getDecimals();
        return BlockchainUtils.toWei(amount, decimalsFrom);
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
                InstrumentKey instrumentKey = new InstrumentKey(coinTo + coinFrom, dexInfo);
                DexPathItem dexPathItem = new DexPathItem();
                dexPathItem.setDex(dexInfo);
                dexPathItem.setTokenFrom(tokenFrom);
                dexPathItem.setTokenTo(tokenTo);
                dexPathItem.setInstrumentKey(instrumentKey);
                dexPathItems.add(dexPathItem);
            }
            return dexPathItems;
        } else {
            return new ArrayList<>();
        }
    }
}
