package com.aa.dexrt.util;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class AtomicAverageTest {
    @Test
    public void test() {
        AtomicAverage atomicAverage = new AtomicAverage();
        atomicAverage.accumulateAngGet(1);
        atomicAverage.accumulateAngGet(2);
        atomicAverage.accumulateAngGet(3);
        Assertions.assertEquals(2.0, atomicAverage.get());
        atomicAverage.accumulateAngGet(4);
        atomicAverage.accumulateAngGet(5);
        Assertions.assertEquals(3.0, atomicAverage.get());
    }
}
