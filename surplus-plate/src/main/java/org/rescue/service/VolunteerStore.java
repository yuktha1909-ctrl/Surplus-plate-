package org.rescue.service;

import org.rescue.model.Volunteer;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class VolunteerStore {

    private final Map<Long, Volunteer> volunteers = new ConcurrentHashMap<>();
    private final AtomicLong idSeq = new AtomicLong(10);

    public VolunteerStore() {
        Instant now = Instant.now();
        registerDirect(new Volunteer(
                1L, "Yuktha Kumar", "yuktha@surplusplate.org", "+91 99001 22334",
                "Indiranagar, Bengaluru", "Flexible (Weekdays & Weekends)", 18,
                now.minus(Duration.ofDays(60))
        ));

        registerDirect(new Volunteer(
                2L, "Rahul Sharma", "rahul.s@volunteer.org", "+91 98451 99887",
                "Koramangala, Bengaluru", "Evenings (5 PM - 9 PM)", 7,
                now.minus(Duration.ofDays(20))
        ));

        registerDirect(new Volunteer(
                3L, "Sneha Patil", "sneha.p@volunteer.org", "+91 98862 33445",
                "Whitefield, Bengaluru", "Weekends (Morning & Afternoon)", 12,
                now.minus(Duration.ofDays(45))
        ));
    }

    private void registerDirect(Volunteer v) {
        volunteers.put(v.id(), v);
    }

    public Volunteer register(String name, String email, String phone, String location, String availability) {
        long id = idSeq.incrementAndGet();
        Volunteer v = new Volunteer(id, name, email, phone, location, availability, 0, Instant.now());
        volunteers.put(id, v);
        return v;
    }

    public List<Volunteer> findAll() {
        return volunteers.values().stream()
                .sorted(Comparator.comparing(Volunteer::completedPickups).reversed())
                .toList();
    }

    public Optional<Volunteer> findById(long id) {
        return Optional.ofNullable(volunteers.get(id));
    }

    public Optional<Volunteer> findByEmail(String email) {
        return volunteers.values().stream()
                .filter(v -> v.email().equalsIgnoreCase(email.trim()))
                .findFirst();
    }

    public void incrementCompleted(long volunteerId) {
        volunteers.computeIfPresent(volunteerId, (k, v) -> v.withIncrementedPickups());
    }
}
