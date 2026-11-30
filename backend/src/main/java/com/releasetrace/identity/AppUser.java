package com.releasetrace.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class AppUser {
    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Column(name = "full_name", nullable = false, length = 160)
    private String fullName;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "rbac_role", nullable = false, length = 24)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(name = "stakeholder_type", nullable = false, length = 24)
    private StakeholderType stakeholderType;

    @Column(name = "notifications_enabled", nullable = false)
    private boolean notificationsEnabled;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AppUser() { }

    public AppUser(Organization organization, String fullName, String email, String passwordHash,
                   Role role, StakeholderType stakeholderType, boolean notificationsEnabled) {
        this.id = UUID.randomUUID();
        this.organization = organization;
        this.fullName = fullName.trim();
        this.email = email.trim().toLowerCase(java.util.Locale.ROOT);
        this.passwordHash = passwordHash;
        this.role = role;
        this.stakeholderType = stakeholderType;
        this.notificationsEnabled = notificationsEnabled;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Organization getOrganization() { return organization; }
    public UUID getOrganizationId() { return organization.getId(); }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public StakeholderType getStakeholderType() { return stakeholderType; }
    public boolean isNotificationsEnabled() { return notificationsEnabled; }
    public void setNotificationsEnabled(boolean notificationsEnabled) {
        this.notificationsEnabled = notificationsEnabled;
    }
    public Instant getCreatedAt() { return createdAt; }
}
