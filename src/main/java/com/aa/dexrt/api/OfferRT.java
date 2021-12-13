package com.aa.dexrt.api;

public class OfferRT implements IRTDataVO {
    private double price;

    public OfferRT(double price) {
        this.price = price;
    }

    @Override
    public String getDataType() {
        return "";
    }
}
