package com.aa.dexrt.configuration;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

@Configuration
@PropertySource(value = {"classpath:application-common.properties"})
public class ApplicationConfiguration {

}
