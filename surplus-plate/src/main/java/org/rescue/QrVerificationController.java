package org.rescue;

import org.rescue.Listing;
import org.rescue.ListingStore;
import org.rescue.model.PickupTask;
import org.rescue.model.TaskStatus;
import org.rescue.service.NotificationService;
import org.rescue.service.PickupTaskStore;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Controller
public class QrVerificationController {

    private final PickupTaskStore taskStore;
    private final ListingStore listingStore;
    private final NotificationService notificationService;

    public QrVerificationController(PickupTaskStore taskStore, ListingStore listingStore, NotificationService notificationService) {
        this.taskStore = taskStore;
        this.listingStore = listingStore;
        this.notificationService = notificationService;
    }

    @GetMapping("/verify")
    public String showVerificationPage(
            @RequestParam(required = false) String code,
            Model model
    ) {
        model.addAttribute("initialCode", code != null ? code : "");
        model.addAttribute("notifications", notificationService.getRecentNotifications());
        model.addAttribute("unreadCount", notificationService.getUnreadCount());
        return "qr-verify";
    }

    @PostMapping("/verify/submit")
    public String verifyForm(
            @RequestParam String token,
            RedirectAttributes flash
    ) {
        Map<String, Object> result = processVerification(token);
        boolean success = Boolean.TRUE.equals(result.get("success"));

        if (success) {
            flash.addFlashAttribute("notice", (String) result.get("message"));
            flash.addFlashAttribute("verifiedTask", result.get("task"));
        } else {
            flash.addFlashAttribute("problem", (String) result.get("message"));
        }

        return "redirect:/verify?code=" + token;
    }

    @PostMapping("/api/verify-qr")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> verifyApi(@RequestBody Map<String, String> payload) {
        String token = payload.get("token");
        Map<String, Object> response = processVerification(token);
        return ResponseEntity.ok(response);
    }

    private Map<String, Object> processVerification(String token) {
        Map<String, Object> result = new HashMap<>();

        if (token == null || token.isBlank()) {
            result.put("success", false);
            result.put("code", "INVALID");
            result.put("message", "Invalid QR code. Token is empty.");
            return result;
        }

        String clean = token.trim();
        Optional<PickupTask> taskOpt = taskStore.findByQrToken(clean);

        if (taskOpt.isEmpty()) {
            // Check direct listing tokens as fallback
            Optional<Listing> listingOpt = listingStore.all().stream()
                    .filter(l -> clean.equalsIgnoreCase(l.qrCodeToken()))
                    .findFirst();

            if (listingOpt.isPresent()) {
                Listing l = listingOpt.get();
                result.put("success", true);
                result.put("code", "RESERVATION_VERIFIED");
                result.put("message", "Direct Reservation verified for: " + l.title() + " (" + l.donor() + "). Safe collection confirmed.");
                result.put("title", l.title());
                result.put("donor", l.donor());
                result.put("portions", l.portions());
                return result;
            }

            result.put("success", false);
            result.put("code", "INVALID");
            result.put("message", "Unrecognized or invalid QR Code. No matching active pickup or reservation found.");
            return result;
        }

        PickupTask task = taskOpt.get();

        // Check if already delivered/completed (PREVENT REUSE)
        if (task.status() == TaskStatus.DELIVERED) {
            result.put("success", false);
            result.put("code", "ALREADY_USED");
            result.put("message", "Single-use QR Code has ALREADY been used and fulfilled. Completed delivery on: " + task.deliveredAt());
            result.put("task", task);
            return result;
        }

        // Check if expired
        if (task.deadline().isBefore(Instant.now())) {
            result.put("success", false);
            result.put("code", "EXPIRED");
            result.put("message", "Pickup deadline has expired (" + task.deadline() + "). Food can no longer be safely collected.");
            result.put("task", task);
            return result;
        }

        // State Transition: AVAILABLE/ACCEPTED -> PICKED_UP, or PICKED_UP -> DELIVERED
        TaskStatus nextStatus;
        String actionText;
        if (task.status() == TaskStatus.AVAILABLE || task.status() == TaskStatus.ACCEPTED) {
            nextStatus = TaskStatus.PICKED_UP;
            taskStore.updateStatus(task.id(), nextStatus);
            actionText = "Pickup Handover Verified! Food is now in transit.";
            notificationService.notify(
                    "QR_PICKUP_VERIFIED",
                    "Food Handover Confirmed",
                    "QR Code verified for " + task.foodTitle() + ". Marked as Picked Up.",
                    "ALL",
                    "/volunteer/dashboard"
            );
        } else {
            nextStatus = TaskStatus.DELIVERED;
            taskStore.updateStatus(task.id(), nextStatus);
            actionText = "Final Delivery & Handover Completed! QR code is now retired.";
            notificationService.notify(
                    "QR_DELIVERY_VERIFIED",
                    "Delivery Handover Confirmed",
                    "QR Code verified at destination for " + task.foodTitle() + ". Successfully delivered!",
                    "ALL",
                    "/volunteer/dashboard"
            );
        }

        PickupTask updatedTask = taskStore.findById(task.id()).orElse(task);

        result.put("success", true);
        result.put("code", "VERIFIED");
        result.put("message", actionText + " [" + updatedTask.foodTitle() + " - " + updatedTask.portions() + " meals]");
        result.put("newStatus", nextStatus.name());
        result.put("task", updatedTask);
        return result;
    }
}
