package com.aa.dexrt.util;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class ThreadUtil {
    public static void safeSleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            log.info("InterruptedException: ", e);
        }
    }
}
