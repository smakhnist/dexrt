package com.aa.dexrt.service.price.service;

import com.aa.dexrt.api.DexOfferLevel;

import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.DexPair;
import com.aa.dexrt.domain.InstrumentUtil;
import com.aa.dexrt.service.price.service.entities.DexArbResponseOffers;
import com.aa.dexrt.service.price.service.entities.DexPathItem;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@AllArgsConstructor
@Slf4j
public class DexArbPriceService {

    private final CachedPriceService cachedPriceService;
    private final MultiDexPriceService multiDexPriceService;

    public DexArbResponseOffers getOffers(String pair, String tokenId, double amount) {
        log.info(String.format("start %s", pair));
        List<DexOfferLevel> levels = new ArrayList<>();
        String quote = InstrumentUtil.getQuoteCurrency(pair);
        String base = InstrumentUtil.getBaseCurrency(pair, quote);

        String quoteTokenId = ConfigurationConstants.QUOTE_CURRENCY_TOKENS.get(quote);

        Map<Double, DexOfferLevel> singleDexLevels = cachedPriceService.getBestAsksForPair(pair);
        if (!CollectionUtils.isEmpty(singleDexLevels) && singleDexLevels.get(amount) != null) {
            DexOfferLevel singleDexAsk = singleDexLevels.get(amount);
            // we get prices for:
            //   singleDexAsk vs singleDexBid
            //   singleDexAsk vs multiDexBid

            // for debug
            try {
                levels.addAll(getPricesForAsk(singleDexAsk, pair, quote, base, tokenId, quoteTokenId, amount));
            } catch (Exception e) {
                log.error(String.format("Exception while getPricesForAsk execution. Pair:%s, amount:%s", pair, amount));
                throw e;
            }
        }

//        DexOfferLevel multiDexAsk = multiDexPriceService.getBestAsk(quote, base, quoteTokenId, tokenId, amount);
//        if (multiDexAsk != null) {
//            // we get prices for:
//            // multiDexAsk vs singleDexBid
//            // multiDexAsk vs multiDexBid
//            levels.addAll(getPricesForAsk(multiDexAsk, pair, quote, base, tokenId, quoteTokenId, amount));
//        }

        log.info(String.format("end %s", pair));
        return new DexArbResponseOffers(levels);
    }

    private List<DexOfferLevel> getPricesForAsk(DexOfferLevel ask, String pair, String quote,
                                                String base, String tokenId, String quoteTokenId, double amount) {
        List<DexOfferLevel> levels = new ArrayList<>();

        double newAmount = amount / ask.getPrice();

        Map<Double, DexOfferLevel> singleDexBidLevels = cachedPriceService.getBestBidsForPair(pair);
        if (!CollectionUtils.isEmpty(singleDexBidLevels) && singleDexBidLevels.get(amount) != null) {
            // we look dex which best bid
            DexInfo bestBidDex = singleDexBidLevels.get(amount).getPath().get(0).getDexPair().getDex();
            DexPair invertedDexPair = new DexPair(quote + base, bestBidDex);
            // we request ask for inverted pair. We need exactly amount in base coin
            DexOfferLevel singleDexBid = cachedPriceService.getAskPrice(invertedDexPair, quoteTokenId, tokenId, newAmount);
            levels.add(getPriceForBidAsk(ask, singleDexBid, amount, newAmount));
        }
//
//        DexOfferLevel multiDexBid = multiDexPriceService.getBestAsk(base, quote, tokenId, quoteTokenId, newAmount);
//
//        if (multiDexBid != null) {
//            levels.add(getPriceForBidAsk(ask, multiDexBid, amount, newAmount));
//        }

        return levels;
    }

    private DexOfferLevel getPriceForBidAsk(DexOfferLevel ask, DexOfferLevel bid, double amount, double askAmount) {
        double price = 1 / (askAmount / bid.getPrice() / amount);

        List<DexPathItem> path = new ArrayList<>();
        path.addAll(ask.getPath());
        path.addAll(bid.getPath());

        return new DexOfferLevel(amount, price, path, 0);
    }
}
