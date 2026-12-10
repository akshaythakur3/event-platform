package com.eventplatform;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface OrganizationRepository extends JpaRepository<Organization, Long> {
    Optional<Organization> findByEmailIgnoreCase(String email);
    List<Organization> findAllByOrderByCreatedAtDesc();
    boolean existsByIdAndActiveTrue(Long id);
    long countByActiveTrue();
}
