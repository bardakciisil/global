package com.producing.global.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository <User, UUID> {

    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);

    List<User> findAllByGuestTrueAndCreatedAtBefore(Instant time);
    
}
