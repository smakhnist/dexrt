package com.aa.dexrt.blockchain;

import com.aa.dexrt.service.blockchain.BlockchainUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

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
    public void testFromWei2() {
        // len to 31, decimals to 32
        for (int i = 1; i < 32; i++) {
            BigInteger wei = new BigInteger("9".repeat(i));
            for (int j = 0; j < 32 ; j++) {
                try {
                    Assertions.assertEquals(BlockchainUtils.fromWeiObsolete(wei, j), BlockchainUtils.fromWei(wei, j), 1.0E-9);
                } catch (AssertionFailedError e) {
                    System.out.printf("filed test. %s wei, %s decimals%n", wei, j);
                    throw e;
                }
            }

        }
    }

    @Test
    public void testToWei() {
        Assertions.assertEquals(BlockchainUtils.toWei(0.3, 18), new BigInteger("300000000000000000"));
        Assertions.assertEquals(BlockchainUtils.toWei(2988.50348000205, 18), new BigInteger("2988503480002050000000"));
        Assertions.assertEquals(BlockchainUtils.toWei(7704146.250510421, 18), new BigInteger("7704146250510421000000000"));
    }

    @Disabled
    @Test
    public void testSpeedFromWei() {
        long start = System.currentTimeMillis();
        BigInteger wei = new BigInteger("2988503480002049855102");
        for (long i = 0; i < 100000; i++) {
            BlockchainUtils.fromWei(wei, 18);
        }
        System.out.printf("%s ms%n", System.currentTimeMillis() - start);
    }
}
