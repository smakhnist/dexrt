package com.aa.dexrt.service.price.service;


import com.aa.dexrt.domain.DexInfo;
import com.aa.dexrt.domain.DexPair;
import com.aa.dexrt.junit.OnSpringBootTest;
import com.aa.dexrt.service.price.service.entities.PriceResponse;
import com.aa.dexrt.util.ThreadUtil;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.web.WebAppConfiguration;

import java.util.Date;


@Disabled
@WebAppConfiguration
public class BlockchainPriceServiceIntegrationTestMain extends OnSpringBootTest {

    class PriceFeedListener implements IPriceUpdateListener {

        @Override
        public void onUpdate(long blockNumber, long blockTime) {
            System.out.println(String.format("block: %s - %s", blockNumber, new Date(blockTime)));
            PriceResponse priceResponse = blockchainPriceService.getPrice(new DexPair("CAKEBUSD", DexInfo.PANCAKESWAP), 12);
            System.out.println(priceResponse);
        }
    }

    @Autowired
    BlockchainPriceService blockchainPriceService;


    @Test
    @Disabled
    public void testPrice() {
        blockchainPriceService.start();
        PriceFeedListener priceFeedListener = new PriceFeedListener();
        blockchainPriceService.addPriceUpdateListener(priceFeedListener);
        ThreadUtil.safeSleep(100000);

    }
}
