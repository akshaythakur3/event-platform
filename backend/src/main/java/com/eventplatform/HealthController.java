package com.eventplatform;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
@RequestMapping("/api/health")
class HealthController {
    @GetMapping
    Map<String, String> health() {
        return Map.of("status", "ok");
    }
}
