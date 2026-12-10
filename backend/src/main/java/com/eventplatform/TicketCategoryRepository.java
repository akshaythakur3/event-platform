package com.eventplatform;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TicketCategoryRepository extends JpaRepository<TicketCategory, Long> {
    interface EventCapacity {
        Long getEventId();
        Long getCapacity();
    }

    List<TicketCategory> findAllByEventIdOrderById(Long eventId);
    void deleteAllByEventId(Long eventId);

    @Query("select t.eventId as eventId, sum(t.capacity) as capacity from TicketCategory t " +
           "where t.eventId in :eventIds group by t.eventId")
    List<EventCapacity> sumCapacityByEventIds(@Param("eventIds") Collection<Long> eventIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TicketCategory t where t.id = :id")
    Optional<TicketCategory> lockById(@Param("id") Long id);
}
