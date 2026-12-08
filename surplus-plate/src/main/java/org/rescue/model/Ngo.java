package org.rescue.model;

import java.time.Instant;

/**
 * NGO Account Model for Surplus Plate.
 * Default status for newly registered NGOs is always PENDING.
 */
public record Ngo(
        long id,
        String name,
        String contactPerson,
        String email,
        String phone,
        String address,
        String registrationNumber,
        String verificationDetails,
        VerificationStatus status,
        Instant registeredAt
) {
    public Ngo withStatus(VerificationStatus newStatus) {
        return new Ngo(id, name, contactPerson, email, phone, address, registrationNumber, verificationDetails, newStatus, registeredAt);
    }
}
