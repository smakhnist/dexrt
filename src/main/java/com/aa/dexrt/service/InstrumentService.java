package com.aa.dexrt.service;

import javax.annotation.PostConstruct;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.domain.InstrumentKey;

public class InstrumentService {
    @PostConstruct
    private void postConstruct(){

    }

    public Instrument getInstrument(InstrumentKey instrumentKey) {
        // todo
        return null;
    }
}
