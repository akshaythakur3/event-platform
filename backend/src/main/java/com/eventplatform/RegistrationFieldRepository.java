package com.eventplatform;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RegistrationFieldRepository extends JpaRepository<RegistrationField, Long> {
    List<RegistrationField> findAllByEventIdOrderByPosition(Long eventId);
    void deleteAllByEventId(Long eventId);
}
