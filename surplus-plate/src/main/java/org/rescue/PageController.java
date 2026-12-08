package org.rescue;

import org.rescue.ListingStore.ReservationResult;
import org.rescue.service.NotificationService;
import org.rescue.service.PickupTaskStore;
import org.rescue.service.QrCodeService;
import org.rescue.service.VolunteerStore;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Controller
public class PageController {

    private static final DateTimeFormatter EXPIRY_FORMATTER = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)
            .withZone(ZoneId.of("Asia/Kolkata"));

    /** What the template needs per food card. */
    public record Card(
            Listing listing,
            long secondsLeft,
            int percentLeft,
            String expiryStatus,        // "normal", "warning", "critical", "expired"
            String formattedExpiry,     // e.g. "28 Nov, 7:00 PM"
            String timeRemainingText,   // e.g. "Expires in 2 h 15 min" or "EXPIRED"
            boolean expired,
            boolean fullyClaimed,
            String qrCodeBase64
    ) {}

    private final ListingStore store;
    private final NotificationService notificationService;
    private final QrCodeService qrCodeService;
    private final PickupTaskStore pickupTaskStore;
    private final VolunteerStore volunteerStore;

    public PageController(
            ListingStore store,
            NotificationService notificationService,
            QrCodeService qrCodeService,
            PickupTaskStore pickupTaskStore,
            VolunteerStore volunteerStore
    ) {
        this.store = store;
        this.notificationService = notificationService;
        this.qrCodeService = qrCodeService;
        this.pickupTaskStore = pickupTaskStore;
        this.volunteerStore = volunteerStore;
    }

    @GetMapping("/")
    public String home(@RequestParam(required = false) String category, Model model) {
        Instant now = Instant.now();
        List<Listing> sourceListings = store.all();

        List<Card> cards = sourceListings.stream().map(l -> {
            boolean isExpired = now.isAfter(l.expiresAt());
            boolean isFullyClaimed = l.availablePortions() <= 0 || l.reserved();
            long leftSeconds = Math.max(0, Duration.between(now, l.expiresAt()).toSeconds());
            long totalSeconds = Math.max(1, Duration.between(l.listedAt(), l.expiresAt()).toSeconds());
            int pct = isExpired ? 0 : (int) Math.max(0, Math.min(100, leftSeconds * 100 / totalSeconds));

            String formattedExpiry = EXPIRY_FORMATTER.format(l.expiresAt());

            String expiryStatus;
            String timeRemainingText;

            if (isExpired) {
                expiryStatus = "expired";
                timeRemainingText = "EXPIRED";
            } else if (leftSeconds < 2 * 3600) {
                expiryStatus = "critical"; // < 2 hours
                timeRemainingText = formatRemainingTime(leftSeconds);
            } else if (leftSeconds < 8 * 3600) {
                expiryStatus = "warning";  // 2 - 8 hours
                timeRemainingText = formatRemainingTime(leftSeconds);
            } else {
                expiryStatus = "normal";   // > 8 hours
                timeRemainingText = formatRemainingTime(leftSeconds);
            }

            String qrBase64 = isFullyClaimed && l.qrCodeToken() != null ? qrCodeService.generateQrCodeDataUrl(l.qrCodeToken()) : "";
            return new Card(l, leftSeconds, pct, expiryStatus, formattedExpiry, timeRemainingText, isExpired, isFullyClaimed, qrBase64);
        }).toList();

        model.addAttribute("cards", cards);
        model.addAttribute("categories", store.categories());
        model.addAttribute("active", category == null ? "" : category);

        // Feature 4: Notifications for the UI
        model.addAttribute("notifications", notificationService.getRecentNotifications());
        model.addAttribute("unreadCount", notificationService.getUnreadCount());

        // Feature 2 & 3: Statistics counters
        model.addAttribute("totalVolunteers", volunteerStore.findAll().size());
        int portionsRescued = store.all().stream()
                .mapToInt(l -> l.totalPortions() - l.availablePortions())
                .sum();
        model.addAttribute("portionsRescued", portionsRescued);

        return "index";
    }

    private String formatRemainingTime(long seconds) {
        if (seconds <= 0) return "EXPIRED";
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        if (hours >= 24) {
            long days = hours / 24;
            long remHours = hours % 24;
            return "Expires in " + days + "d " + remHours + "h";
        } else if (hours > 0) {
            return "Expires in " + hours + " h " + minutes + " min";
        } else {
            return "Expires in " + Math.max(1, minutes) + " min";
        }
    }

    @PostMapping("/claim/{id}")
    public String claim(
            @PathVariable long id,
            @RequestParam(defaultValue = "1") int quantity,
            @RequestParam(required = false) String category,
            RedirectAttributes flash
    ) {
        String qrToken = "SP-CLAIM-" + id + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        ReservationResult res = store.reservePartial(id, quantity, qrToken);

        if (res.success()) {
            Listing listing = res.updatedListing();
            String expiryStr = EXPIRY_FORMATTER.format(listing.expiresAt());

            // Auto-create Pickup Task so volunteers can fulfill this partial/full reservation run
            pickupTaskStore.createTaskForReservation(
                    listing.id(),
                    listing.title() + " (" + res.quantityReserved() + " units reserved)",
                    listing.donor(),
                    listing.address(),
                    listing.latitude(),
                    listing.longitude(),
                    "Registered Community Distribution Center",
                    "Indiranagar Community Shelter, Bengaluru",
                    res.quantityReserved(),
                    listing.storage(),
                    listing.expiresAt(),
                    qrToken
            );

            // Push real-time notification
            notificationService.notify(
                    "RESERVATION_CONFIRMED",
                    "Food Donation Reserved (" + res.quantityReserved() + " units)",
                    res.quantityReserved() + " units of " + listing.title() + " reserved! Remaining stock: "
                            + res.remainingQuantity() + " units. Pickup before: " + expiryStr,
                    "ALL",
                    "/#listings"
            );

            String qrDataUrl = qrCodeService.generateQrCodeDataUrl(qrToken);
            flash.addFlashAttribute("claimedQrCode", qrDataUrl);
            flash.addFlashAttribute("claimedQrToken", qrToken);
            flash.addFlashAttribute("claimedTitle", listing.title());
            flash.addFlashAttribute("claimedQuantity", res.quantityReserved());
            flash.addFlashAttribute("claimedRemaining", res.remainingQuantity());
            flash.addFlashAttribute("claimedDonor", listing.donor());
            flash.addFlashAttribute("claimedAddress", listing.address());
            flash.addFlashAttribute("claimedExpiry", expiryStr);

            flash.addFlashAttribute("notice", "Reservation Successful! You reserved " + res.quantityReserved()
                    + " units of " + listing.title() + ". Donor: " + listing.donor()
                    + ". Pickup address: " + listing.address()
                    + ". Remaining quantity: " + res.remainingQuantity() + " units. Pickup before: " + expiryStr);
        } else {
            flash.addFlashAttribute("problem", res.errorMessage());
        }

        return "redirect:/" + (category == null || category.isBlank() ? "" : "?category=" + category) + "#listings";
    }
}
