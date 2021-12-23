package com.aa.dexrt.controller;

import com.aa.dexrt.controller.dto.HealthMonitorDto;
import com.aa.dexrt.controller.mapper.DtoMapper;
import com.aa.dexrt.service.HealthMonitor;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController()
@RequestMapping("/dexrt")
@RequiredArgsConstructor
public class AdminController {
    private final DtoMapper dtoMapper;
    private final HealthMonitor healthMonitor;

    @GetMapping("/health")
    public HealthMonitorDto getHealth() {
        return dtoMapper.toDto(healthMonitor);
    }

    @PostMapping("/reset-health")
    public HealthMonitorDto resetHealth() {
        return dtoMapper.toDto(healthMonitor.reset());
    }

    @GetMapping("/echo")
    public String echo() {
        return "echo from dexrt";
    }
}
