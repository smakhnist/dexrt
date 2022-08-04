package com.aa.dexrt.service.databank.dto;

import lombok.Data;

@Data
public class RTQuotesMessage extends RTMessage{
    DatabankQuote data;
    String symbol;
    long departureTime;
}
