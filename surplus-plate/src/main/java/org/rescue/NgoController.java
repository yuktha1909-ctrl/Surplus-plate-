package org.rescue;

import org.rescue.model.Ngo;
import org.rescue.model.VerificationStatus;
import org.rescue.ListingStore;
import org.rescue.service.NgoStore;
import org.rescue.service.NotificationService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/ngo")
public class NgoController {

    private final NgoStore ngoStore;
    private final ListingStore listingStore;
    private final NotificationService notificationService;

    public NgoController(NgoStore ngoStore, ListingStore listingStore, NotificationService notificationService) {
        this.ngoStore = ngoStore;
        this.listingStore = listingStore;
        this.notificationService = notificationService;
    }

    @GetMapping("/register")
    public String showRegistration(Model model) {
        return "ngo-register";
    }

    @PostMapping("/register")
    public String register(
            @RequestParam String name,
            @RequestParam String contactPerson,
            @RequestParam String email,
            @RequestParam String phone,
            @RequestParam String address,
            @RequestParam String registrationNumber,
            @RequestParam String verificationDetails,
            RedirectAttributes flash
    ) {
        if (name.isBlank() || email.isBlank() || phone.isBlank()) {
            flash.addFlashAttribute("problem", "Please fill in all mandatory NGO registration fields.");
            return "redirect:/ngo/register";
        }

        Ngo newNgo = ngoStore.register(name, contactPerson, email, phone, address, registrationNumber, verificationDetails);

        // Feature 4: Push real notification
        notificationService.notify(
                "NGO_REGISTERED",
                "New NGO Registration Submitted",
                "NGO '" + newNgo.name() + "' registered and pending verification review.",
                "ADMIN",
                "/ngo/dashboard"
        );

        flash.addFlashAttribute("notice", "Registration submitted successfully! Your NGO profile is currently under review by our safety compliance team.");
        return "redirect:/ngo/dashboard?id=" + newNgo.id();
    }

    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(required = false, defaultValue = "1") long id, Model model) {
        List<Ngo> allNgos = ngoStore.findAll();
        Ngo currentNgo = ngoStore.findById(id).orElseGet(() -> allNgos.isEmpty() ? null : allNgos.get(0));

        model.addAttribute("currentNgo", currentNgo);
        model.addAttribute("allNgos", allNgos);
        model.addAttribute("availableDonations", listingStore.open(null));
        model.addAttribute("allDonations", listingStore.all());
        model.addAttribute("notifications", notificationService.getRecentNotifications());
        model.addAttribute("unreadCount", notificationService.getUnreadCount());

        return "ngo-dashboard";
    }

    @PostMapping("/verify/{id}")
    public String verifyNgo(
            @PathVariable long id,
            @RequestParam String action,
            RedirectAttributes flash
    ) {
        VerificationStatus newStatus = "approve".equalsIgnoreCase(action) ? VerificationStatus.VERIFIED : VerificationStatus.REJECTED;
        boolean ok = ngoStore.updateStatus(id, newStatus);

        if (ok) {
            Ngo ngo = ngoStore.findById(id).orElse(null);
            String ngoName = ngo != null ? ngo.name() : "NGO #" + id;

            notificationService.notify(
                    "NGO_VERIFICATION",
                    "NGO Verification Updated",
                    ngoName + " verification status changed to: " + newStatus.getDisplayName(),
                    "NGO",
                    "/ngo/dashboard?id=" + id
            );

            flash.addFlashAttribute("notice", "NGO status successfully updated to " + newStatus.getDisplayName() + ".");
        } else {
            flash.addFlashAttribute("problem", "Could not find NGO record to update.");
        }

        return "redirect:/ngo/dashboard?id=" + id;
    }
}
