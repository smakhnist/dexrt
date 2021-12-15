package com.aa.dexrt.util;

public class StopWatch {
    private final long startTime;
    private Long stopTime;

    public StopWatch() {
        startTime = System.currentTimeMillis();
    }

    public long stop() {
        if (stopTime == null) {
            stopTime = System.currentTimeMillis();
        }
        return stopTime - startTime;
    }
}
