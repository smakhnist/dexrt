package com.aa.dexrt.controller;

import com.aa.dexrt.domain.Instrument;
import com.aa.dexrt.service.InstrumentService;
import com.aa.dexrt.service.RTFeedPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/dexrt/api")
@RequiredArgsConstructor
@Slf4j
public class ApiController {

    private final InstrumentService instrumentService;
    private final RTFeedPublisher rtFeedPublisher;

    @GetMapping("/instruments")
    public List<Instrument> getInstruments() {
        return instrumentService.loadInstruments();
    }

    @PostMapping("/activate-all-updates")
    public List<String> activateAllUpdates(@RequestParam String sessionId, @RequestParam String pair) {
        return rtFeedPublisher.putAllUpdatesEntry(sessionId, pair);
    }

    @PostMapping("/deactivate-all-updates")
    public List<String> deactivateAllUpdates(@RequestParam String sessionId, @RequestParam String pair) {
        return rtFeedPublisher.removeAllUpdatesEntry(sessionId, pair);
    }
}
