package com.producing.global.user;

import java.util.UUID;

import com.producing.global.common.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Enumerated;
import jakarta.persistence.EnumType;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "users")
public class User extends AuditableEntity {

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserRole role = UserRole.USER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserStatus status = UserStatus.ACTIVE;

    @Column(nullable = false)
    private boolean emailVerified = false;

    // The default lets the column be added to a table that already has rows.
    @Column(nullable = false, updatable = false, columnDefinition = "boolean not null default false")
    private boolean guest = false;

    /** A visitor of the demo. No password matches the empty hash, so nobody can sign in as one. */
    public static User guest() {
        User user = register("guest-" + UUID.randomUUID() + "@demo.invalid", "", "Guest");
        user.setGuest(true);
        return user;
    }

    public static User register(String email, String passwordHash, String fullName) {
      
      User user = new User();
      user.setEmail(email);
      user.setPasswordHash(passwordHash);
      user.setFullName(fullName);
      return user;

    }
}