package org.rescue;

import java.time.Instant;
import java.util.UUID;

/**
 * One surplus food donation batch with GPS coordinates, partial stock tracking, and QR token.
 * Immutable record; partial reservations return updated copies.
 */
public record Listing(
        long id,
        String title,
        String donor,
        String category,
        int totalPortions,
        int availablePortions,
        String storage,
        String allergens,
        Instant listedAt,
        Instant expiresAt,
        boolean reserved,
        double latitude,
        double longitude,
        String address,
        String qrCodeToken
) {
    // Backwards-compatible accessor so existing listing.portions() calls remain functional
    public int portions() {
        return availablePortions;
    }

    // Backwards-compatible 14-parameter constructor (initializes total = portions, available = reserved ? 0 : portions)
    public Listing(long id, String title, String donor, String category, int portions,
                   String storage, String allergens, Instant listedAt, Instant expiresAt,
                   boolean reserved, double latitude, double longitude, String address, String qrCodeToken) {
        this(id, title, donor, category, portions, reserved ? 0 : portions, storage, allergens, listedAt, expiresAt, reserved, latitude, longitude, address, qrCodeToken);
    }

    // Backwards-compatible 10-parameter constructor
    public Listing(long id, String title, String donor, String category, int portions,
                   String storage, String allergens, Instant listedAt, Instant expiresAt,
                   boolean reserved) {
        this(id, title, donor, category, portions, reserved ? 0 : portions, storage, allergens, listedAt, expiresAt, reserved,
                12.9716, 77.5946, "Central Kitchen, Bangalore",
                "SP-" + id + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
    }

    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }

    public boolean isFullyClaimed() {
        return availablePortions <= 0 || reserved;
    }

    /**
     * Create an updated copy after claiming a partial quantity.
     */
    public Listing withClaimedQuantity(int quantityClaimed, String token) {
        int newAvailable = Math.max(0, availablePortions - quantityClaimed);
        boolean fullyReserved = (newAvailable == 0);
        String assignedToken = (token != null && !token.isBlank()) ? token : qrCodeToken;
        return new Listing(id, title, donor, category, totalPortions, newAvailable, storage, allergens, listedAt, expiresAt, fullyReserved, latitude, longitude, address, assignedToken);
    }

    public Listing reservedCopy() {
        String token = qrCodeToken != null ? qrCodeToken : ("SP-" + id + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        return new Listing(id, title, donor, category, totalPortions, 0, storage, allergens, listedAt, expiresAt, true, latitude, longitude, address, token);
    }

    public Listing reservedCopy(String token) {
        return new Listing(id, title, donor, category, totalPortions, 0, storage, allergens, listedAt, expiresAt, true, latitude, longitude, address, token);
    }
}
