package com.aa.dexrt.util;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class ThreadUtil {
    private final static String THREAD_NAME_KEYWORD = "-thread-";
    public static void safeSleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            log.info("InterruptedException: ", e);
        }
    }

    // copy paste of Executors.newFixedThreadPool in order to have an access to queue (size)
    public static ThreadPoolExecutor newFixedThreadPoolExposed(int nThreads) {
        return newFixedThreadPoolExposed(nThreads, 0L);
    }
    public static ThreadPoolExecutor newFixedThreadPoolExposed(int nThreads, long keepAliveTime) {
        return new ThreadPoolExecutor(nThreads, nThreads,
                keepAliveTime, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<Runnable>());
    }


    // returns thread number in the pool (first thread in the pool starts with 1)
    public static Integer getThreadNumber() {
        String threadName = Thread.currentThread().getName();
        return Integer.parseInt(threadName.substring(threadName.lastIndexOf(THREAD_NAME_KEYWORD) + THREAD_NAME_KEYWORD.length()));
    }


    public static ThreadPoolExecutor newSingleThreadExecutorExposed() {
        return newFixedThreadPoolExposed(1);
    }
}
