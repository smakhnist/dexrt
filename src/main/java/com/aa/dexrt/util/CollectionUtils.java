package com.aa.dexrt.util;

import org.springframework.lang.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class CollectionUtils {
    public static <T> List<T> joinLists(@Nullable List<T> list1, @Nullable List<T> list2){
        List<T> result = new ArrayList<>(Optional.ofNullable(list1).orElse(Collections.emptyList()));
        result.addAll(Optional.ofNullable(list2).orElse(Collections.emptyList()));
        return result;
    }
}
