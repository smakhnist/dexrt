package com.aa.dexrt.service;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.InstrumentKey;
import com.aa.dexrt.repository.InstrumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
            instrumentsCache.put(new InstrumentKey(instrument.getPair(), instrument.getPrimaryDexInfo()), instrument);
        }
        return instruments;
    }
}
