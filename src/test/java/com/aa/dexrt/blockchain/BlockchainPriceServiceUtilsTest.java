package com.aa.dexrt.blockchain;

import com.aa.dexrt.service.price.service.BlockchainPriceServiceUtils;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class BlockchainPriceServiceUtilsTest {

    @Test
    public void testCombinations() {
        List<List<Integer>> result = new ArrayList<>();
        BlockchainPriceServiceUtils.combinations(2, 2, Arrays.asList(500, 1000, 1500, 2000), result);
        Assertions.assertEquals(12, result.size());

        result = new ArrayList<>();
        BlockchainPriceServiceUtils.combinations(1, 2, Arrays.asList(500, 1000, 1500, 2000), result);
        Assertions.assertEquals(16, result.size());

    }

    @Test
    public void testCombinations2() {
        List<List<String>> result = new ArrayList<>();
        List<String> paths = List.of(
                "0xbb4cdb9cbd36b01bd1cbaebf2de08d9173bc095c",
                "0xe9e7cea3dedca5984780bafc599bd69add087d56",
                "0x2170ed0880ac9a755fd29b2688956bd959f933f8",
                "0x55d398326f99059fF775485246999027B3197955",
                "0x7130d2a12b9bcbfae4f2634d864a1ee1ce3ead9c",
                "0x8AC76a51cc950d9822D68b83fE1Ad97B32Cd580d",
                "0x0E09FaBB73Bd3Ade0a17ECC321fD13a19e81cE82"
        );
        BlockchainPriceServiceUtils.combinations(1, 1, paths, result);
        Assertions.assertEquals(paths.size(), result.size());

        BlockchainPriceServiceUtils.combinations(1, 2, paths, result);
        Assertions.assertEquals(49, result.size());

    }
}
