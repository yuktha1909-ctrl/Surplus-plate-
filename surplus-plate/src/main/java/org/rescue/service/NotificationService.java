package org.rescue.service;

import org.rescue.model.AppNotification;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class NotificationService {

    private final Map<Long, AppNotification> notifications = new ConcurrentHashMap<>();
    private final AtomicLong idSeq = new AtomicLong(100);
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public NotificationService() {
        Instant now = Instant.now();
        pushDirect(new AppNotification(
                1L, "DONATION_ADDED", "New Hot Meal Batch Listed",
                "Hotel demo kitchen listed 40 boxes of Veg biryani in Indiranagar.",
                "ALL", "/#listings", now.minus(Duration.ofMinutes(25)), false
        ));
        pushDirect(new AppNotification(
                2L, "DEADLINE_ALERT", "Pickup Window Closing Soon",
                "Sliced bread (25 loaves) reaches safe consumption limit in 3 hours.",
                "ALL", "/#listings", now.minus(Duration.ofMinutes(10)), false
        ));
        pushDirect(new AppNotification(
                3L, "VOLUNTEER_UPDATE", "Volunteer Pickup Dispatched",
                "Volunteer Yuktha Kumar accepted delivery task for Curd cups to Akshaya Shelter.",
                "NGO", "/volunteer/dashboard", now.minus(Duration.ofMinutes(5)), false
        ));
    }

    private void pushDirect(AppNotification notification) {
        notifications.put(notification.id(), notification);
    }

    public AppNotification notify(String type, String title, String message, String targetRole, String linkUrl) {
        long id = idSeq.incrementAndGet();
        AppNotification notif = new AppNotification(id, type, title, message, targetRole, linkUrl, Instant.now(), false);
        notifications.put(id, notif);

        // Broadcast to live SSE listeners
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("notification").data(notif));
            } catch (IOException e) {
                emitters.remove(emitter);
            }
        }
        return notif;
    }

    public List<AppNotification> getRecentNotifications() {
        return notifications.values().stream()
                .sorted(Comparator.comparing(AppNotification::timestamp).reversed())
                .limit(25)
                .toList();
    }

    public long getUnreadCount() {
        return notifications.values().stream().filter(n -> !n.read()).count();
    }

    public void markAllRead() {
        notifications.replaceAll((k, v) -> v.asRead());
    }

    public void markRead(long id) {
        notifications.computeIfPresent(id, (k, v) -> v.asRead());
    }

    public SseEmitter registerEmitter() {
        SseEmitter emitter = new SseEmitter(180_000L); // 3 min timeout
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));
        return emitter;
    }
}
