package com.aa.dexrt.configuration;

import java.time.Duration;

import com.aa.dexrt.service.RTFeedPublisher;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.event.EventListener;
import org.springframework.web.client.RestTemplate;

@Configuration
@PropertySource(value = {"classpath:application-common.properties"})
public class ApplicationConfiguration {
    @Bean
    public RestTemplateBuilder restTemplateBuilder() {
        return new RestTemplateBuilder()
                .setReadTimeout(Duration.ofSeconds(5))
                .setConnectTimeout(Duration.ofSeconds(5));
    }

    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder restTemplateBuilder) {
        return restTemplateBuilder.build();
    }

    @EventListener(ApplicationReadyEvent.class)
    public void setupConfigs(ApplicationReadyEvent event) {
        RTFeedPublisher rtFeedPublisher = event.getApplicationContext().getBean(RTFeedPublisher.class);
        rtFeedPublisher.start();
    }
}
