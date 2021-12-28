package com.aa.dexrt.controller;

import java.util.Arrays;
import java.util.Date;
import java.util.Map;

import com.aa.dexrt.controller.dto.HealthMonitorDto;
import com.aa.dexrt.controller.mapper.DtoMapper;
import com.aa.dexrt.service.HealthMonitor;
import com.aa.dexrt.service.RTFeedPublisher;
import com.aa.dexrt.spring.BuildPropertiesAware;
import com.aa.dexrt.util.ThreadUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static java.util.Objects.requireNonNullElse;

@RestController()
@RequestMapping("/dexrt")
@RequiredArgsConstructor
public class AdminController {
    private final DtoMapper dtoMapper;
    private final HealthMonitor healthMonitor;
    private final RTFeedPublisher rtFeedPublisher;
    private final BuildPropertiesAware buildPropertiesAware;
    private final Environment environment;
    private final Date APPLICATION_START_DATE = new Date();

    @GetMapping("/health")
    public HealthMonitorDto getHealth() {
        return dtoMapper.toDto(healthMonitor, rtFeedPublisher.getRTFeedPublisherStats());
    }

    @PostMapping("/reset-health")
    public HealthMonitorDto resetHealth() {
        return dtoMapper.toDto(healthMonitor.reset(), rtFeedPublisher.getRTFeedPublisherStats());
    }

    @GetMapping("/is-alive")
    public boolean isAlive() {
        return rtFeedPublisher.isAlive();
    }

    @PostMapping("/stop")
    public String stop() {
        rtFeedPublisher.stop();
        return "Stop executed";
    }

    @PostMapping("/stop-optimization")
    public String stopOptimization() {
        if (rtFeedPublisher.stopActiveOptimization()){
            return "Stop optimization executed";
        } else {
            return "There is no running pool optimization process";
        }
    }

    @PostMapping("/restart")
    public String restart() {
        rtFeedPublisher.stop();
        ThreadUtil.safeSleep(1000); // may be sleep a second
        rtFeedPublisher.start();
        return "Restarted";
    }

    @GetMapping("/build-info")
    public Map<String, Object> getBuildInfo() {
        BuildProperties buildProperties = buildPropertiesAware.getBuildProperties();
        return Map.of(
                "started-date", APPLICATION_START_DATE,
                "spring.profiles.active", Arrays.toString(environment.getActiveProfiles()),
                "version", requireNonNullElse(buildProperties.getVersion(), "undefined"),
                "buildNumber", requireNonNullElse(buildProperties.get("buildNumber"), "undefined"),
                "branchName", requireNonNullElse(buildProperties.get("branchName"), "undefined")
        );
    }

    @GetMapping("/echo")
    public String echo() {
        return "echo from dexrt";
    }
}
