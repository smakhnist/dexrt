package com.aa.dexrt.spring.property;

import lombok.Data;
import org.springframework.data.annotation.Id;

@Data
public class Property {
    @Id
    private String id;
    private String key;
    private Object value;
}
