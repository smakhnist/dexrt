package com.aa.dexrt.controller;

import com.aa.dexrt.controller.dto.HealthMonitorDto;
import com.aa.dexrt.controller.mapper.DtoMapper;
import com.aa.dexrt.service.HealthMonitor;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController("/dexrt/admin")
@RequiredArgsConstructor
public class AdminController {
    private final DtoMapper dtoMapper;
    private final HealthMonitor healthMonitor;

    @GetMapping("/health")
    public HealthMonitorDto getHealth() {
        return dtoMapper.toDto(healthMonitor);
    }
}
