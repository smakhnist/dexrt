package com.aa.dexrt.util;

// String with Hash Value

import lombok.Getter;

/**
 * String WHV (With Hash Value). We use lower string hash in order to comply with ignore case logic
 */
@Getter
public class StringWHV {
    private final String s;
    private final long lowerHash;

    public StringWHV(String s) {
        this.s = s;
        this.lowerHash = s.toLowerCase().hashCode();
    }
}
