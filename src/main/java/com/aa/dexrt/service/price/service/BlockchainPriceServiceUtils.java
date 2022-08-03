package com.aa.dexrt.service.price.service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

public class BlockchainPriceServiceUtils {

    public static <T> List<List<T>> generatePaths(List<T> input, int maxLen) {
        List<List<T>> result = new ArrayList<>();
        combinations(maxLen, input, result);
        return result;
    }

    private static <T> void combinations(int maxLen, List<T> input, List<List<T>> result) {
        int numArrays = (int) Math.pow(input.size(), maxLen);

        for (int i = 0; i < numArrays; i++) {
            result.add(new ArrayList<>());
        }
        for (int j = 0; j < maxLen; j++) {
            int period = (int) Math.pow(input.size(), maxLen - j - 1);
            for (int i = 0; i < numArrays; i++) {
                List<T> current = result.get(i);
                int index = i / period % input.size();
                if (!current.contains(input.get(index))) {
                    current.add(j, input.get(index));
                }
            }
        }
    }
}
