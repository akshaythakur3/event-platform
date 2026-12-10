package com.eventplatform;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
class EventController {
    private final EventService eventService;
    private final LocalImageStorage imageStorage;

    EventController(EventService eventService, LocalImageStorage imageStorage) {
        this.eventService = eventService;
        this.imageStorage = imageStorage;
    }

    @GetMapping("/dashboard")
    ApiDtos.Dashboard dashboard(Authentication authentication) {
        return eventService.dashboard(organizationId(authentication));
    }

    @GetMapping("/events")
    List<ApiDtos.EventSummary> events(Authentication authentication) {
        return eventService.listEvents(organizationId(authentication));
    }

    @PostMapping("/events")
    ApiDtos.EventDetail create(Authentication authentication, @Valid @RequestBody ApiDtos.EventRequest request) {
        return eventService.create(organizationId(authentication), request);
    }

    @GetMapping("/events/{id}")
    ApiDtos.EventDetail get(Authentication authentication, @PathVariable Long id) {
        return eventService.getEvent(organizationId(authentication), id);
    }

    @PutMapping("/events/{id}")
    ApiDtos.EventDetail update(Authentication authentication, @PathVariable Long id,
                               @Valid @RequestBody ApiDtos.EventRequest request) {
        return eventService.update(organizationId(authentication), id, request);
    }

    @DeleteMapping("/events/{id}")
    ResponseEntity<Void> delete(Authentication authentication, @PathVariable Long id) {
        Long organizationId = organizationId(authentication);
        eventService.deleteEvent(organizationId, id).forEach(url -> imageStorage.deleteEventImage(id, url));
        return ResponseEntity.noContent().build();
    }

    @PutMapping(value = "/events/{id}/banner", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ApiDtos.BannerUploadResponse uploadBanner(Authentication authentication, @PathVariable Long id,
                                               @RequestPart("file") MultipartFile file) {
        Long organizationId = organizationId(authentication);
        eventService.checkOwnership(organizationId, id);
        String bannerUrl = imageStorage.storeEventImage(id, file);
        String previousUrl = eventService.updateImage(organizationId, id, bannerUrl, false);
        imageStorage.deleteEventImage(id, previousUrl);
        return new ApiDtos.BannerUploadResponse(bannerUrl);
    }

    @PutMapping(value = "/events/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ApiDtos.EventLogoUploadResponse uploadEventLogo(Authentication authentication, @PathVariable Long id,
                                                     @RequestPart("file") MultipartFile file) {
        eventService.checkOwnership(organizationId(authentication), id);
        String logoUrl = imageStorage.storeEventImage(id, file);
        String previousUrl = eventService.updateImage(organizationId(authentication), id, logoUrl, true);
        imageStorage.deleteEventImage(id, previousUrl);
        return new ApiDtos.EventLogoUploadResponse(logoUrl);
    }

    @PatchMapping("/events/{id}/state")
    ApiDtos.EventDetail changeState(Authentication authentication, @PathVariable Long id,
                                    @RequestBody ApiDtos.EventStateRequest request) {
        return eventService.changeState(organizationId(authentication), id, request);
    }

    @GetMapping("/events/{id}/registrations")
    List<ApiDtos.RegistrationView> participants(
            Authentication authentication, @PathVariable Long id,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long ticketId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to) {
        return eventService.participantList(organizationId(authentication), id, q, ticketId, from, to);
    }

    @GetMapping(value = "/events/{id}/registrations.csv", produces = "text/csv")
    ResponseEntity<byte[]> export(Authentication authentication, @PathVariable Long id,
                                  @RequestParam(required = false) String q,
                                  @RequestParam(required = false) Long ticketId,
                                  @RequestParam(required = false) LocalDate from,
                                  @RequestParam(required = false) LocalDate to) {
        ApiDtos.RegistrationExport data = eventService.exportRegistrations(
                organizationId(authentication), id, q, ticketId, from, to);
        StringBuilder csv = new StringBuilder("Registration ID,Registered At,Ticket Category");
        data.fields().forEach(field -> csv.append(',').append(csv(field.label())));
        csv.append("\r\n");
        for (ApiDtos.RegistrationView row : data.registrations()) {
            csv.append(csv(row.registrationId())).append(',')
                    .append(csv(row.registeredAt().toString())).append(',')
                    .append(csv(row.ticketCategory()));
            data.fields().forEach(field -> csv.append(',').append(csv(row.answers().get(field.key()))));
            csv.append("\r\n");
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=participants.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private Long organizationId(Authentication authentication) {
        return (Long) authentication.getPrincipal();
    }

    static String csv(String value) {
        String safe = value == null ? "" : value;
        if (safe.matches("^[\\s\\p{Cntrl}]*[=+@-].*")) safe = "'" + safe;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
