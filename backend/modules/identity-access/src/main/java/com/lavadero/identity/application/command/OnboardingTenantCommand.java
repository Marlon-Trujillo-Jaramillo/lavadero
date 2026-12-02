package com.lavadero.identity.application.command;

import com.lavadero.tenant.domain.model.Vertical;

/** {@code vertical} nula significa lavadero (spec 017). */
public record OnboardingTenantCommand(
    String tenantNombre,
    String tenantNit,
    String tenantSlug,
    String adminEmail,
    String adminPassword,
    String adminNombre,
    Vertical vertical) {}
