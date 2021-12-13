package com.aa.dexrt.controller;

import com.aa.dexrt.service.RTServerWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

@RestController("/dexrt/admin")
@RequiredArgsConstructor
public class AdminController {
    private RTServerWebSocketHandler handler;

}
