package org.rescue;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe In-Memory Store for Surplus Donations with GPS Coordinates
 * and Atomic Partial Stock Reservations.
 */
@Component
public class ListingStore {

    /**
     * Outcome of a partial or full reservation attempt.
     */
    public record ReservationResult(
            boolean success,
            String errorCode, // null on success; "EXPIRED", "SOLD_OUT", "INSUFFICIENT_STOCK", "INVALID_QTY", "NOT_FOUND"
            String errorMessage,
            Listing updatedListing,
            int quantityReserved,
            int remainingQuantity
    ) {}

    private final Map<Long, Listing> items = new ConcurrentHashMap<>();

    public ListingStore() {
        Instant now = Instant.now();
        // 1. Indiranagar Kitchen - Cooked Biryani (40 boxes total, 40 available)
        add(1, "Veg biryani, 40 boxes", "Hotel demo kitchen", "Cooked", 40, 40,
                "Keep hot, above 60 °C", "Dairy", now.minus(Duration.ofMinutes(30)), now.plus(Duration.ofHours(3)),
                false, 12.9784, 77.6408, "12th Main, 100 Feet Rd, Indiranagar, Bengaluru", "SP-BIRYANI-01");

        // 2. Koramangala Bakery - Bread loaves (100 total, 100 available)
        add(2, "Sliced bread, 25 loaves", "Demo bakery", "Bakery", 100, 100,
                "Room temperature", "Gluten, milk", now.minus(Duration.ofHours(2)), now.plus(Duration.ofHours(14)),
                false, 12.9352, 77.6245, "80 Feet Road, 5th Block, Koramangala, Bengaluru", "SP-BREAD-02");

        // 3. Malleshwaram Dairy - Curd cups (60 units total, 60 available)
        add(3, "Curd cups, 60 units", "Demo dairy counter", "Chilled", 60, 60,
                "Keep below 5 °C", "Milk", now.minus(Duration.ofHours(5)), now.plus(Duration.ofHours(20)),
                false, 13.0031, 77.5643, "Sampige Road, 7th Cross, Malleshwaram, Bengaluru", "SP-CURD-03");

        // 4. Whitefield Catering - Rice & dal (30 packs total, 30 available)
        add(4, "Rice and dal packs", "Demo caterer", "Cooked", 30, 30,
                "Keep hot, above 60 °C", "None declared", now.minus(Duration.ofHours(1)), now.plus(Duration.ofHours(5)),
                false, 12.9698, 77.7499, "ITPB Main Road, Whitefield, Bengaluru", "SP-RICEDAL-04");

        // 5. MG Road Supermarket - Biscuits (240 cartons total, 240 available)
        add(5, "Packaged biscuits, 12 cartons", "Demo supermarket", "Packaged", 240, 240,
                "Dry shelf", "Gluten, nuts", now.minus(Duration.ofDays(1)), now.plus(Duration.ofHours(18)),
                false, 12.9756, 77.6066, "Residency Rd, Near MG Road, Bengaluru", "SP-BISCUIT-05");

        // 6. Brigade Road Cafe - Expired batch (To test and verify EXPIRED display & reservation prevention)
        add(6, "Assorted morning pastries", "Brigade Cafe & Deli", "Bakery", 25, 25,
                "Room temperature", "Gluten, eggs", now.minus(Duration.ofHours(8)), now.minus(Duration.ofMinutes(45)),
                false, 12.9740, 77.6075, "Brigade Road, Ashok Nagar, Bengaluru", "SP-EXPIRED-06");

        // 7. Indiranagar Kitchen - Fully claimed batch (To test and verify SOLD OUT / FULLY CLAIMED display)
        add(7, "South Indian thali meals", "Annapoorna Kitchen", "Cooked", 50, 0,
                "Keep hot, above 60 °C", "Mustard", now.minus(Duration.ofHours(2)), now.plus(Duration.ofHours(2)),
                true, 12.9790, 77.6415, "CMH Road, Indiranagar, Bengaluru", "SP-CLAIMED-07");
    }

    private void add(long id, String title, String donor, String cat, int totalPortions, int availablePortions,
                     String storage, String allergens, Instant listed, Instant expires, boolean reserved,
                     double lat, double lng, String address, String qrToken) {
        items.put(id, new Listing(id, title, donor, cat, totalPortions, availablePortions, storage, allergens,
                listed, expires, reserved, lat, lng, address, qrToken));
    }

    public Optional<Listing> get(long id) {
        return Optional.ofNullable(items.get(id));
    }

    public List<Listing> all() {
        return items.values().stream()
                .sorted(Comparator.comparing(Listing::expiresAt))
                .toList();
    }

    /**
     * Non-expired food listings, optionally filtered by category.
     */
    public List<Listing> open(String category) {
        Instant now = Instant.now();
        return items.values().stream()
                .filter(l -> l.expiresAt().isAfter(now))
                .filter(l -> category == null || category.isBlank() || l.category().equalsIgnoreCase(category))
                .sorted(Comparator.comparing(Listing::expiresAt))
                .toList();
    }

    public List<String> categories() {
        return items.values().stream().map(Listing::category).distinct().sorted().toList();
    }

    /**
     * Atomically reserve a partial or full quantity from a surplus listing.
     * Thread-safe against race conditions and concurrent requests.
     */
    public ReservationResult reservePartial(long id, int requestedQuantity, String qrToken) {
        if (requestedQuantity <= 0) {
            return new ReservationResult(false, "INVALID_QTY", "Requested quantity must be at least 1 unit.", null, 0, 0);
        }

        AtomicReference<ReservationResult> resultRef = new AtomicReference<>();

        items.compute(id, (k, current) -> {
            if (current == null) {
                resultRef.set(new ReservationResult(false, "NOT_FOUND", "Food listing #" + id + " was not found.", null, 0, 0));
                return null;
            }

            // Expiry check
            if (Instant.now().isAfter(current.expiresAt())) {
                resultRef.set(new ReservationResult(false, "EXPIRED",
                        "This food batch has expired on " + current.expiresAt() + " and can no longer be reserved for safety.",
                        current, 0, current.availablePortions()));
                return current;
            }

            // Stock availability check
            if (current.availablePortions() <= 0 || current.reserved()) {
                resultRef.set(new ReservationResult(false, "SOLD_OUT",
                        "This food donation is already FULLY CLAIMED / SOLD OUT. No portions remain.",
                        current, 0, 0));
                return current;
            }

            // Partial quantity bounds check
            if (requestedQuantity > current.availablePortions()) {
                resultRef.set(new ReservationResult(false, "INSUFFICIENT_STOCK",
                        "Requested quantity (" + requestedQuantity + " units) exceeds currently available stock ("
                                + current.availablePortions() + " units).",
                        current, 0, current.availablePortions()));
                return current;
            }

            // Atomic partial deduction
            int newAvailable = current.availablePortions() - requestedQuantity;
            boolean nowFullyReserved = (newAvailable == 0);
            String tokenToUse = (qrToken != null && !qrToken.isBlank()) ? qrToken : current.qrCodeToken();

            Listing updated = new Listing(
                    current.id(),
                    current.title(),
                    current.donor(),
                    current.category(),
                    current.totalPortions(),
                    newAvailable,
                    current.storage(),
                    current.allergens(),
                    current.listedAt(),
                    current.expiresAt(),
                    nowFullyReserved,
                    current.latitude(),
                    current.longitude(),
                    current.address(),
                    tokenToUse
            );

            resultRef.set(new ReservationResult(true, null, "Reserved successfully!", updated, requestedQuantity, newAvailable));
            return updated;
        });

        return resultRef.get();
    }

    /**
     * Atomically reserve all remaining stock of a listing and assign a generated QR verification token.
     */
    public boolean reserve(long id, String qrToken) {
        Listing current = items.get(id);
        if (current == null) return false;
        int qtyToReserve = Math.max(1, current.availablePortions());
        ReservationResult res = reservePartial(id, qtyToReserve, qrToken);
        return res.success();
    }

    public boolean reserve(long id) {
        return reserve(id, "SP-CLAIM-" + id + "-" + System.currentTimeMillis());
    }
}
