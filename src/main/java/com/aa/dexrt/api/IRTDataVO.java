package com.aa.dexrt.api;

import com.fasterxml.jackson.annotation.JsonIgnore;

public interface IRTDataVO {
    @JsonIgnore
    String getDataType();
}
