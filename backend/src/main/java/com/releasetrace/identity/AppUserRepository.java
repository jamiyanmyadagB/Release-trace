package com.releasetrace.identity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {
    Optional<AppUser> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<AppUser> findByIdAndOrganization_Id(UUID id, UUID organizationId);
    List<AppUser> findAllByOrganization_IdOrderByCreatedAtAsc(UUID organizationId);
    List<AppUser> findAllByOrganization_IdAndNotificationsEnabledTrueOrderByCreatedAtAsc(UUID organizationId);
}
