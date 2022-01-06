package com.aa.dexrt.spring.property;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Getter
public class ReloadableValueDto {
    private String key;
    private Class<?> propertyClass;
    private Object value;
    private boolean isMongo;
    private String beanClass;
}
