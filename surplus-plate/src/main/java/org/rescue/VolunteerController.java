package org.rescue;

import org.rescue.model.PickupTask;
import org.rescue.model.TaskStatus;
import org.rescue.model.Volunteer;
import org.rescue.service.NotificationService;
import org.rescue.service.PickupTaskStore;
import org.rescue.service.VolunteerStore;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/volunteer")
public class VolunteerController {

    private final VolunteerStore volunteerStore;
    private final PickupTaskStore pickupTaskStore;
    private final NotificationService notificationService;

    public VolunteerController(
            VolunteerStore volunteerStore,
            PickupTaskStore pickupTaskStore,
            NotificationService notificationService
    ) {
        this.volunteerStore = volunteerStore;
        this.pickupTaskStore = pickupTaskStore;
        this.notificationService = notificationService;
    }

    @GetMapping("/register")
    public String showRegister(Model model) {
        return "volunteer-register";
    }

    @PostMapping("/register")
    public String register(
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String phone,
            @RequestParam String location,
            @RequestParam String availability,
            RedirectAttributes flash
    ) {
        if (name.isBlank() || email.isBlank()) {
            flash.addFlashAttribute("problem", "Please enter your name and contact email.");
            return "redirect:/volunteer/register";
        }

        Volunteer v = volunteerStore.register(name, email, phone, location, availability);

        notificationService.notify(
                "VOLUNTEER_REGISTERED",
                "New Volunteer Joined",
                v.name() + " registered for food rescue pickups in " + v.location() + ".",
                "ALL",
                "/volunteer/dashboard?id=" + v.id()
        );

        flash.addFlashAttribute("notice", "Welcome to the Surplus Plate Volunteer Network, " + v.name() + "!");
        return "redirect:/volunteer/dashboard?id=" + v.id();
    }

    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(required = false, defaultValue = "1") long id, Model model) {
        List<Volunteer> allVolunteers = volunteerStore.findAll();
        Volunteer currentVolunteer = volunteerStore.findById(id).orElseGet(() -> allVolunteers.isEmpty() ? null : allVolunteers.get(0));

        long volId = currentVolunteer != null ? currentVolunteer.id() : 1L;

        model.addAttribute("currentVolunteer", currentVolunteer);
        model.addAttribute("allVolunteers", allVolunteers);
        model.addAttribute("availableTasks", pickupTaskStore.findAvailable());
        model.addAttribute("assignedTasks", pickupTaskStore.findByVolunteer(volId));
        model.addAttribute("allTasks", pickupTaskStore.findAll());
        model.addAttribute("notifications", notificationService.getRecentNotifications());
        model.addAttribute("unreadCount", notificationService.getUnreadCount());

        return "volunteer-dashboard";
    }

    @PostMapping("/task/{taskId}/accept")
    public String acceptTask(
            @PathVariable long taskId,
            @RequestParam(defaultValue = "1") long volunteerId,
            RedirectAttributes flash
    ) {
        Volunteer volunteer = volunteerStore.findById(volunteerId).orElse(null);
        String volName = volunteer != null ? volunteer.name() : "Volunteer #" + volunteerId;

        boolean success = pickupTaskStore.acceptTask(taskId, volunteerId, volName);

        if (success) {
            PickupTask task = pickupTaskStore.findById(taskId).orElse(null);
            String title = task != null ? task.foodTitle() : "Batch #" + taskId;

            notificationService.notify(
                    "TASK_ACCEPTED",
                    "Pickup Task Accepted",
                    volName + " has accepted pickup for: " + title,
                    "ALL",
                    "/volunteer/dashboard?id=" + volunteerId
            );

            flash.addFlashAttribute("notice", "Task accepted! Please proceed to the donor pickup location before the deadline.");
        } else {
            flash.addFlashAttribute("problem", "This task was already claimed by another volunteer or has passed its deadline.");
        }

        return "redirect:/volunteer/dashboard?id=" + volunteerId;
    }

    @PostMapping("/task/{taskId}/status")
    public String updateStatus(
            @PathVariable long taskId,
            @RequestParam String status,
            @RequestParam(defaultValue = "1") long volunteerId,
            RedirectAttributes flash
    ) {
        TaskStatus newStatus;
        try {
            newStatus = TaskStatus.valueOf(status == null ? "" : status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("problem", "Invalid task status.");
            return "redirect:/volunteer/dashboard?id=" + volunteerId;
        }
        boolean ok = pickupTaskStore.updateStatus(taskId, newStatus);

        if (ok) {
            PickupTask task = pickupTaskStore.findById(taskId).orElse(null);
            String title = task != null ? task.foodTitle() : "Task #" + taskId;

            if (newStatus == TaskStatus.DELIVERED) {
                volunteerStore.incrementCompleted(volunteerId);
                notificationService.notify(
                        "DELIVERY_COMPLETED",
                        "Meal Delivery Completed!",
                        title + " safely delivered to destination shelter.",
                        "ALL",
                        "/volunteer/dashboard?id=" + volunteerId
                );
            } else if (newStatus == TaskStatus.PICKED_UP) {
                notificationService.notify(
                        "PICKUP_COMPLETED",
                        "Food Picked Up by Volunteer",
                        title + " is now in transit with volunteer.",
                        "NGO",
                        "/volunteer/dashboard?id=" + volunteerId
                );
            }

            flash.addFlashAttribute("notice", "Task status updated to: " + newStatus.getLabel());
        } else {
            flash.addFlashAttribute("problem", "Failed to update task status.");
        }

        return "redirect:/volunteer/dashboard?id=" + volunteerId;
    }
}
