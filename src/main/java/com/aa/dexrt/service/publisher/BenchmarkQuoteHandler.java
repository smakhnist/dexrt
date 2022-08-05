package com.aa.dexrt.service.publisher;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.SubscriptionItem;
import com.aa.dexrt.domain.SubscriptionItemKey;
import com.aa.dexrt.service.databank.dto.DatabankQuote;
import com.aa.dexrt.service.price.service.BlockchainPriceService;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.service.publisher.predicates.BenchmarkQuotePredicate;
import com.aa.dexrt.util.Triple;
import com.aa.dexrt.util.Tuple;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class BenchmarkQuoteHandler implements SubscriptionItemsHandler {

    private final BlockchainPriceService blockchainPriceService;
    private final BenchmarkQuotePredicate benchmarkQuotePredicate;
    private final Supplier<DatabankQuote> databankSupplier;

    public BenchmarkQuoteHandler(BlockchainPriceService blockchainPriceService, BenchmarkQuotePredicate benchmarkQuotePredicate, Supplier<DatabankQuote> databankQuoteSupplier) {
        this.blockchainPriceService = blockchainPriceService;
        this.benchmarkQuotePredicate = benchmarkQuotePredicate;
        this.databankSupplier = databankQuoteSupplier;
    }

    @Override
    public List<Triple<SubscriptionItem, PriceResponse, DatabankQuote>> handle(List<SubscriptionItem> subscriptionItems, Instrument instrument, Map<SubscriptionItemKey, PriceResponse> currentResponseCache) {
        List<Triple<SubscriptionItem, PriceResponse, DatabankQuote>> feedUpdates = new ArrayList<>();
        for (SubscriptionItem subscriptionItem : subscriptionItems) {
            try {
                // may be we already have price in cache after DexArbSubscriptionItemsHandler has been processed
                PriceResponse priceResponse = currentResponseCache.get(subscriptionItem.getKey());

                if (priceResponse == null) {
                    priceResponse = blockchainPriceService.getPrice(instrument, subscriptionItem.getAmount());
                }

                if (priceResponse != null) {
                    currentResponseCache.put(subscriptionItem.getKey(), priceResponse);

                    DatabankQuote databankQuote = databankSupplier.get();
                    if (databankQuote == null || !benchmarkQuotePredicate.testPopulate(priceResponse, databankQuote)) { // if normal condition and no negative spread - we stop there
                        break;
                    }

                    feedUpdates.add(new Triple<>(subscriptionItem, priceResponse, databankQuote));
                }
            } catch (Exception e) {
                log.error("Can not get price", e);
            }
        }
        return feedUpdates;
    }
}
