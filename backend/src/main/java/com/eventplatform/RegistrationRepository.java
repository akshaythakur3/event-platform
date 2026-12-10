package com.eventplatform;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Collection;
import java.util.List;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    interface EventRegistrationCount {
        Long getEventId();
        Long getRegistrations();
    }

    interface TicketRegistrationCount {
        Long getTicketCategoryId();
        Long getRegistrations();
    }

    interface OrganizationRegistrationCount {
        Long getOrganizationId();
        Long getRegistrations();
    }

    List<Registration> findAllByEventIdOrderByRegisteredAtDesc(Long eventId);
    long countByEventId(Long eventId);
    long countByTicketCategoryId(Long ticketCategoryId);
    boolean existsByTicketCategoryId(Long ticketCategoryId);

    @Query("select r from Registration r join Event e on e.id = r.eventId " +
           "where e.organization.id = :organizationId order by r.registeredAt desc")
    Page<Registration> findRecentByOrganization(@Param("organizationId") Long organizationId, Pageable pageable);

    @Query("select count(r) from Registration r join Event e on e.id = r.eventId " +
           "where e.organization.id = :organizationId")
    long countByOrganization(@Param("organizationId") Long organizationId);

    @Query("select count(e) from Event e where e.published = true and e.closed = false " +
           "and e.cancelled = false and e.organization.active = true")
    long countPublishedEvents();

    @Query("select r.eventId as eventId, count(r) as registrations from Registration r " +
           "where r.eventId in :eventIds group by r.eventId")
    List<EventRegistrationCount> countByEventIds(@Param("eventIds") Collection<Long> eventIds);

    @Query("select r.ticketCategoryId as ticketCategoryId, count(r) as registrations from Registration r " +
           "where r.ticketCategoryId in :ticketIds group by r.ticketCategoryId")
    List<TicketRegistrationCount> countByTicketIds(@Param("ticketIds") Collection<Long> ticketIds);

    @Query("select e.organization.id as organizationId, count(r) as registrations " +
           "from Registration r join Event e on e.id = r.eventId " +
           "where e.organization.id in :organizationIds group by e.organization.id")
    List<OrganizationRegistrationCount> countByOrganizationIds(
            @Param("organizationIds") Collection<Long> organizationIds);
}
