package com.aa.dexrt.blockchain;

import com.aa.dexrt.service.blockchain.BlockchainUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;

public class BlockchainUtilsTest {
    @Test
    public void testFromWei() {
        Assertions.assertEquals(BlockchainUtils.fromWei(new BigInteger("2988503480002049855102"), 18), 2988.50348000205, 1.0E-9);
        Assertions.assertEquals(BlockchainUtils.fromWei(new BigInteger("299999999999999988"), 18), 0.3, 1.0E-9);

        Assertions.assertEquals(BlockchainUtils.fromWei(new BigInteger("2988503480002049855102242"), 18), 2988503.48000205, 1.0E-9);

        Assertions.assertEquals(BlockchainUtils.fromWeiDoubleConvert(new BigInteger("9999503480002049855102241"), 27), 0.00999950348000205, 1.0E-9);

        Assertions.assertEquals(BlockchainUtils.fromWei(new BigInteger("2988503480002049855102243245645656"), 18), 2.98850348000205E15, 1.0E-9);

        Assertions.assertEquals(BlockchainUtils.fromWei(new BigInteger("298850348000204985510224324564565667672"), 27), 2.9885034800020496E11, 1.0E-9);
    }

    @Test
    public void testToWei() {
        Assertions.assertEquals(BlockchainUtils.toWei(0.3, 18), new BigInteger("299999999999999988"));
        Assertions.assertEquals(BlockchainUtils.toWei(2988.50348000205, 18), new BigInteger("2988503480002049855102"));
    }

    @Disabled
    @Test
    public void testSpeedFromWei() {
        long start = System.currentTimeMillis();
        for (long i = 0; i < 100000; i++) {
            BlockchainUtils.fromWei(new BigInteger("2988503480002049855102"), 18);
        }
        System.out.printf("%s ms%n", System.currentTimeMillis() - start);
    }
}
