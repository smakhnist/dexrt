package com.aa.dexrt.service;

import com.aa.dexrt.configuration.ConfigurationConstants;
import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.InstrumentKey;
import com.aa.dexrt.repository.InstrumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class InstrumentService {
    private final InstrumentRepository instrumentRepository;
    private Map<InstrumentKey, Instrument> instrumentsCache;

    public Instrument getInstrumentByKey(InstrumentKey instrumentKey) {
        return instrumentsCache.get(instrumentKey);
    }

    public List<Instrument> loadInstruments() {
        List<Instrument> instruments = instrumentRepository.findAll();
        instrumentsCache = new HashMap<>(instruments.size());
        for (Instrument instrument : instruments) {
            String quoteCurrency = Instrument.getQuoteCurrency(instrument.getPair());
            instrument.setQuoteCurrency(quoteCurrency);
            instrument.setQuoteCurrencyTokenId(Objects.requireNonNull(ConfigurationConstants.QUOTE_CURRENCY_TOKENS.get(quoteCurrency)));
            InstrumentKey key = new InstrumentKey(instrument.getPair(), instrument.getPrimaryDexInfo());
            instrument.setKey(key);

            instrumentsCache.put(key, instrument);
        }
        return instruments;
    }
}
