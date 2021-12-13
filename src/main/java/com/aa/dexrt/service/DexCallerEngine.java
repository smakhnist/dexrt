package com.aa.dexrt.service;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import com.aa.dexrt.domain.DexPriceResponse;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.repository.InstrumentRepository;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class DexCallerEngine {

    private final DexPriceCallerService dexPriceCallerService;
    private final InstrumentRepository instrumentRepository;
    private final boolean isAsk;
    private final double amount;
    private final Consumer<DexPriceResponse> consumer;


    private final AtomicBoolean isRunning = new AtomicBoolean();

    public void start() {
        if (isRunning.get()){
            throw new IllegalStateException("You're trying to start engine already");
        }
        new Thread(new EngineRunnable()).start();
    }

    private class EngineRunnable implements Runnable {

        @Override
        public void run() {
            isRunning.set(true);
            while (isRunning.get()) {
                List<Instrument> instruments = instrumentRepository.findAll();
                for (Instrument instrument : instruments) {
                    DexPriceResponse dexPriceResponse = dexPriceCallerService.call(instrument.getTokenId(), instrument.getQuoteCurrency(), amount, isAsk);
                    if ("0".equals(dexPriceResponse.getError())) {
                        consumer.accept(dexPriceResponse);
                    } else {
                        // todo kafka log
                    }
                }
            }
        }
    }

    public void stop(){
        isRunning.set(false);
    }
}
