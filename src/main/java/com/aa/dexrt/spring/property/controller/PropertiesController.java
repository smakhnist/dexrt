package com.aa.dexrt.spring.property.controller;

import java.util.List;

import com.aa.dexrt.spring.property.ReloadablePropertiesService;
import com.aa.dexrt.spring.property.ReloadableValueDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/properties")
@Slf4j
public class PropertiesController {
    private final ReloadablePropertiesService reloadablePropertiesService;

    @GetMapping("/reloadable-values")
    public List<ReloadableValueDto> getReloadableValues() throws IllegalAccessException {
        return reloadablePropertiesService.getReloadableProperties();
    }

    @PostMapping("/reloadable-values")
    public void setReloadableValue(@RequestParam(name = "key") String key, @RequestParam(name = "value") String value) throws IllegalAccessException {
        reloadablePropertiesService.setValue(key, value);
    }
}
