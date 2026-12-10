package com.eventplatform;

import java.time.LocalDate;

record RegistrationCreatedEvent(
        String email, String eventName, String ticketName, String registrationId,
        LocalDate eventDate, String venue) {}
