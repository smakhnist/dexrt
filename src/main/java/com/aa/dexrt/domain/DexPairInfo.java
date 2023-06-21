package com.aa.dexrt.domain;

import lombok.Data;
import lombok.ToString;
import org.springframework.data.annotation.Id;

@Data
@ToString
public class DexPairInfo {
    @Id
    private String id;
    private String tokenId;

    private String token0;
    private String token1;
    private boolean exists;
}
