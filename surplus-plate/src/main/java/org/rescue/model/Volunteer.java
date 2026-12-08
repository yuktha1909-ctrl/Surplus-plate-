package org.rescue.model;

import java.time.Instant;

/**
 * Volunteer Account Model for Surplus Plate.
 */
public record Volunteer(
        long id,
        String name,
        String email,
        String phone,
        String location,
        String availability,
        int completedPickups,
        Instant registeredAt
) {
    public Volunteer withIncrementedPickups() {
        return new Volunteer(id, name, email, phone, location, availability, completedPickups + 1, registeredAt);
    }
}
