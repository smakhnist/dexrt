package com.aa.dexrt.api;

import java.util.HashMap;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.bson.types.Symbol;

public class RTDataResponseVO<T extends IRTDataVO> {
    @JsonProperty(value = "type")
    private String serverResponseType;

    public RTDataResponseVO(T data, String instrument) {
        this.data = data;
        this.instrument = instrument;
        this.serverResponseType = data.getDataType();
    }

    public RTDataResponseVO(T data, String instrument, Map<String, Object> optional) {
        this(data, instrument);
        this.optional = optional;
    }

    @JsonProperty(value = "data")
    private T data;

    @JsonProperty(value = "instrument")
    private String instrument;

    @JsonProperty(value = "optional")
    private Map<String, Object> optional = new HashMap<>();
}

