package com.eventplatform;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/public/events")
class PublicEventController {
    private final EventService eventService;

    PublicEventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping("/{slug}")
    ApiDtos.EventDetail get(@PathVariable String slug) {
        return eventService.publicEvent(slug);
    }

    @PostMapping("/{slug}/registrations")
    ApiDtos.RegistrationConfirmation register(@PathVariable String slug,
                                               @Valid @RequestBody ApiDtos.RegistrationRequest request) {
        return eventService.register(slug, request);
    }
}
