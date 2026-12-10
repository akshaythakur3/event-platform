package com.eventplatform;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {
    interface OrganizationEventCount {
        Long getOrganizationId();
        Long getEvents();
    }

    List<Event> findAllByOrderByCreatedAtDesc();
    List<Event> findAllByOrganizationIdOrderByCreatedAtDesc(Long organizationId);
    long countByOrganizationId(Long organizationId);
    @Query("select e.organization.id as organizationId, count(e) as events from Event e " +
           "where e.organization.id in :organizationIds group by e.organization.id")
    List<OrganizationEventCount> countByOrganizationIds(@Param("organizationIds") List<Long> organizationIds);
    Optional<Event> findByIdAndOrganizationId(Long id, Long organizationId);
    @Query("select e from Event e where e.slug = :slug and e.published = true and e.organization.active = true")
    Optional<Event> findPublicEvent(@Param("slug") String slug);
    boolean existsBySlug(String slug);
}
