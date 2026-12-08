package org.rescue.service;

import org.rescue.model.PickupTask;
import org.rescue.model.TaskStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class PickupTaskStore {

    private final Map<Long, PickupTask> tasks = new ConcurrentHashMap<>();
    private final AtomicLong idSeq = new AtomicLong(20);
    private final QrCodeService qrCodeService;

    public PickupTaskStore(QrCodeService qrCodeService) {
        this.qrCodeService = qrCodeService;
        initSampleTasks();
    }

    private void initSampleTasks() {
        Instant now = Instant.now();

        // Task 1: Fresh demo pickup task - AVAILABLE
        createDirectTask(
                1L, 1L, "Veg biryani, 40 boxes", "Hotel demo kitchen",
                "12th Main, 100 Feet Rd, Indiranagar, Bengaluru",
                12.9784, 77.6408,
                "Feeding Hands Foundation",
                "45, CMH Road, Indiranagar, Bengaluru",
                40, "Keep hot, above 60 °C",
                now.plus(Duration.ofHours(3)),
                TaskStatus.AVAILABLE, null, null,
                "SP-TASK-1-BIRYANI"
        );

        // Task 2: Accepted by Volunteer 1
        createDirectTask(
                2L, 2L, "Sliced bread, 25 loaves", "Demo bakery",
                "80 Feet Road, 5th Block, Koramangala, Bengaluru",
                12.9352, 77.6245,
                "Urban Care Community Kitchen",
                "88, Hosur Main Rd, Koramangala, Bengaluru",
                25, "Room temperature",
                now.plus(Duration.ofHours(10)),
                TaskStatus.ACCEPTED, 1L, "Yuktha Kumar",
                "SP-TASK-2-BREAD"
        );

        // Task 3: Picked up and currently in transit
        createDirectTask(
                3L, 3L, "Curd cups, 60 units", "Demo dairy counter",
                "Sampige Road, 7th Cross, Malleshwaram, Bengaluru",
                13.0031, 77.5643,
                "Akshaya Seva Trust Shelter",
                "12, 1st Cross, Malleshwaram, Bengaluru",
                60, "Keep below 5 °C",
                now.plus(Duration.ofHours(18)),
                TaskStatus.PICKED_UP, 2L, "Rahul Sharma",
                "SP-TASK-3-CURD"
        );

        // Task 4: Already completed
        createDirectTask(
                4L, 4L, "Rice and dal packs", "Demo caterer",
                "ITPB Main Road, Whitefield, Bengaluru",
                12.9698, 77.7499,
                "Hope Child Center",
                "ECC Rd, Whitefield, Bengaluru",
                30, "Keep hot, above 60 °C",
                now.plus(Duration.ofHours(4)),
                TaskStatus.DELIVERED, 3L, "Sneha Patil",
                "SP-TASK-4-RICEDAL"
        );
    }

    private void createDirectTask(
            long id,
            long listingId,
            String foodTitle,
            String donorName,
            String pickupAddress,
            double pickupLat,
            double pickupLng,
            String destName,
            String destAddress,
            int portions,
            String storage,
            Instant deadline,
            TaskStatus status,
            Long volId,
            String volName,
            String qrToken
    ) {
        String qrBase64 = qrCodeService.generateQrCodeDataUrl(qrToken);

        PickupTask task = new PickupTask(
                id, listingId, foodTitle, donorName,
                pickupAddress, pickupLat, pickupLng,
                destName, destAddress,
                portions, storage, deadline, status,
                volId, volName, qrToken, qrBase64,
                volId != null
                        ? Instant.now().minus(Duration.ofMinutes(40))
                        : null,
                status == TaskStatus.PICKED_UP
                        || status == TaskStatus.DELIVERED
                        ? Instant.now().minus(Duration.ofMinutes(15))
                        : null,
                status == TaskStatus.DELIVERED
                        ? Instant.now().minus(Duration.ofMinutes(5))
                        : null
        );

        tasks.put(id, task);
    }

    public PickupTask createTaskForReservation(
            long listingId,
            String foodTitle,
            String donorName,
            String pickupAddress,
            double pickupLat,
            double pickupLng,
            String destName,
            String destAddress,
            int portions,
            String storage,
            Instant deadline,
            String qrToken
    ) {
        long id = idSeq.incrementAndGet();

        String qrBase64 = qrCodeService.generateQrCodeDataUrl(qrToken);

        PickupTask task = new PickupTask(
                id, listingId, foodTitle, donorName,
                pickupAddress, pickupLat, pickupLng,
                destName, destAddress,
                portions, storage, deadline,
                TaskStatus.AVAILABLE,
                null, null, qrToken, qrBase64,
                null, null, null
        );

        tasks.put(id, task);
        return task;
    }

    public List<PickupTask> findAll() {
        return tasks.values().stream()
                .sorted(Comparator.comparing(PickupTask::deadline))
                .toList();
    }

    public List<PickupTask> findAvailable() {
        return tasks.values().stream()
                .filter(t -> t.status() == TaskStatus.AVAILABLE
                        && t.deadline().isAfter(Instant.now()))
                .sorted(Comparator.comparing(PickupTask::deadline))
                .toList();
    }

    public List<PickupTask> findByVolunteer(long volunteerId) {
        return tasks.values().stream()
                .filter(t -> t.volunteerId() != null
                        && t.volunteerId() == volunteerId)
                .sorted(Comparator.comparing(PickupTask::deadline))
                .toList();
    }

    public Optional<PickupTask> findById(long id) {
        return Optional.ofNullable(tasks.get(id));
    }

    public Optional<PickupTask> findByQrToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }

        String clean = token.trim();

        return tasks.values().stream()
                .filter(t -> t.qrCodeToken().equalsIgnoreCase(clean))
                .findFirst();
    }

    /**
     * Atomically accept an available pickup task.
     */
    public boolean acceptTask(long taskId, long volunteerId,
                             String volunteerName) {
        AtomicBoolean won = new AtomicBoolean(false);

        tasks.computeIfPresent(taskId, (k, task) -> {
            if (task.status() != TaskStatus.AVAILABLE
                    || !task.deadline().isAfter(Instant.now())) {
                return task;
            }

            won.set(true);
            return task.accept(volunteerId, volunteerName);
        });

        return won.get();
    }

    /**
     * Update task status.
     */
    public boolean updateStatus(long taskId, TaskStatus newStatus) {
        if (newStatus == null || !tasks.containsKey(taskId)) {
            return false;
        }

        tasks.computeIfPresent(taskId, (k, task) -> {
            if (newStatus == TaskStatus.PICKED_UP) {
                if (task.status() == TaskStatus.DELIVERED) {
                    return task;
                }
                return task.markPickedUp();
            }

            if (newStatus == TaskStatus.DELIVERED) {
                if (task.status() == TaskStatus.DELIVERED) {
                    return task;
                }
                return task.markDelivered();
            }

            return task;
        });

        return true;
    }
}