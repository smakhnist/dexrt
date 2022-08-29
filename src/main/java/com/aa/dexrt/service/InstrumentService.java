package com.aa.dexrt.service;

import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.domain.DexPair;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.repository.InstrumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InstrumentService {
    private final InstrumentRepository instrumentRepository;
    private Map<String, Instrument> instrumentsCache;

    public Instrument getInstrumentByPair(String pair) {
        return instrumentsCache.get(pair);
    }

    public List<Instrument> loadInstruments() {
        List<Instrument> instruments = instrumentRepository.findAll();
        instrumentsCache = new HashMap<>(instruments.size());
        for (Instrument instrument : instruments) {
            String quoteCurrency = Instrument.getQuoteCurrency(instrument.getPair());
            instrument.setQuoteCurrency(quoteCurrency);
            instrument.setQuoteCurrencyTokenId(Objects.requireNonNull(ConfigurationConstants.QUOTE_CURRENCY_TOKENS.get(quoteCurrency)));
            instrumentsCache.put(instrument.getPair(), instrument);
        }
        return instruments;
    }

    public List<Instrument> getInstrumentsExcludeCore() {
        return instrumentsCache.values().stream().filter(instrument -> !instrument.isCorePair()).collect(Collectors.toList());
    }
}
