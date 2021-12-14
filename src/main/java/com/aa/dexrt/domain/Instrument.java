package com.aa.dexrt.domain;

import java.util.Set;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.data.annotation.Id;

@Data
@AllArgsConstructor
public class Instrument {
    @Id
    private String id;
    private String pair;
    private String tokenId;
    private Dex dex;
}
