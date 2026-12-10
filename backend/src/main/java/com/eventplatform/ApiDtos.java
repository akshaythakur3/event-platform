package com.eventplatform;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

public final class ApiDtos {
    private ApiDtos() {}

    public record SignupRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 30) String phone,
            @NotBlank @Size(min = 8, max = 72) String password,
            @Size(max = 2000) String description) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
    public record AuthResponse(String token, String name, String email, String role, String organizationLogoUrl) {}
    public record EventStateRequest(boolean published, boolean closed, boolean cancelled) {}

    public record EventRequest(
            @NotBlank @Size(max = 160) String name,
            @NotBlank @Size(max = 2000) String description,
            @NotBlank @Size(max = 80) String category,
            @NotNull LocalDate eventDate,
            @NotNull LocalTime startTime,
            @NotNull LocalTime endTime,
            @NotBlank @Size(max = 240) String venue,
            boolean online,
            @NotBlank @Size(max = 120) String organizerName,
            @NotBlank @Email @Size(max = 254) String contactEmail,
            LocalDate registrationStart,
            LocalDate registrationEnd,
            @NotBlank @Size(max = 180) String pageHeading,
            @Pattern(regexp = "^#[0-9a-fA-F]{6}$") String primaryColor,
            @Pattern(regexp = "^#[0-9a-fA-F]{6}$") String accentColor,
            @Pattern(regexp = "^(DM Sans|Manrope|Georgia)$") String fontFamily,
            @NotEmpty List<@Valid SectionInput> sections,
            @NotEmpty List<@Valid TicketInput> tickets,
            @NotEmpty List<@Valid FieldInput> fields) {}

    public record SectionInput(
            @NotBlank @Pattern(regexp = "^[a-z0-9_]{2,40}$") String key,
            @NotBlank @Size(max = 100) String title,
            @Size(max = 4000) String content,
            boolean enabled) {}

    public record TicketInput(Long id, @NotBlank @Size(max = 80) String name,
                              @Positive int capacity) {}

    public record FieldInput(
            @NotBlank @Pattern(regexp = "^[a-z0-9_]{2,60}$") String key,
            @NotBlank @Size(max = 100) String label,
            @NotBlank String type,
            boolean required,
            List<@NotBlank @Size(max = 100) String> options) {}

    public record TicketView(Long id, String name, int capacity, long registered, long remaining) {}
    public record FieldView(String key, String label, String type, boolean required, List<String> options) {}

    public record EventSummary(
            Long id, String name, String slug, String category, LocalDate eventDate,
            String venue, boolean published, boolean closed, boolean cancelled, long registrations,
            long capacity, long remaining) {}

    public record EventDetail(
            Long id, String name, String slug, String description, String category,
            LocalDate eventDate, LocalTime startTime, LocalTime endTime, String venue,
            boolean online, String organizerName, String contactEmail,
            LocalDate registrationStart, LocalDate registrationEnd, boolean published, boolean closed, boolean cancelled,
            String pageHeading, List<SectionInput> sections,
            String primaryColor, String accentColor, String fontFamily, String bannerUrl, String logoUrl,
            String organizationLogoUrl,
            List<TicketView> tickets, List<FieldView> fields) {}

    public record RegistrationRequest(@NotNull Long ticketCategoryId,
                                      @NotNull @Size(max = 60) Map<@NotBlank @Size(max = 60) String,
                                              @Size(max = 4000) String> answers) {}
    public record RegistrationConfirmation(String registrationId, String eventName) {}
    public record BannerUploadResponse(String bannerUrl) {}
    public record EventLogoUploadResponse(String logoUrl) {}
    public record OrganizationLogoResponse(String logoUrl) {}
    public record RegistrationExport(List<FieldView> fields, List<RegistrationView> registrations) {}

    public record RegistrationView(
            String registrationId, Instant registeredAt, String ticketCategory,
            Map<String, String> answers) {}

    public record Dashboard(
            long totalEvents, long activeEvents, long totalRegistrations,
            List<EventSummary> events, List<RegistrationView> recentRegistrations) {}

    public record AdminOverview(long organizations, long activeOrganizations, long events,
                                long publishedEvents, long registrations) {}
    public record AdminOrganization(Long id, String name, String email, String phone, Instant createdAt,
                                    boolean active, long events, long registrations) {}
    public record AdminEvent(Long id, String name, String slug, String organizationName, String organizationEmail,
                             LocalDate eventDate, boolean published, boolean closed, boolean cancelled, long registrations) {}
    public record OrganizationStatusRequest(boolean active) {}
    public record AdminEventStatusRequest(boolean published, boolean closed, boolean cancelled) {}
}
