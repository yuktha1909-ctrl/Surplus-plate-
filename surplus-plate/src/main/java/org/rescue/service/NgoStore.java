package org.rescue.service;

import org.rescue.model.Ngo;
import org.rescue.model.VerificationStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class NgoStore {

    private final Map<Long, Ngo> ngos = new ConcurrentHashMap<>();
    private final AtomicLong idSeq = new AtomicLong(10);

    public NgoStore() {
        Instant now = Instant.now();
        // Sample pre-seeded NGOs
        registerDirect(new Ngo(
                1L, "Feeding Hands Foundation", "Ananya Sen", "contact@feedinghands.org",
                "+91 98450 12345", "45, CMH Road, Indiranagar, Bengaluru", "NGO-KA-2021-0891",
                "Trust Deed Reg: 442/2021, 12A Certified", VerificationStatus.VERIFIED,
                now.minus(Duration.ofDays(45))
        ));

        registerDirect(new Ngo(
                2L, "Akshaya Seva Trust", "Ramesh Rao", "info@akshayaseva.org",
                "+91 98860 67890", "12, 1st Cross, Malleshwaram, Bengaluru", "NGO-KA-2023-4512",
                "Society Registration: DRB/SOR/2023-24, Submitted for review", VerificationStatus.PENDING,
                now.minus(Duration.ofDays(2))
        ));

        registerDirect(new Ngo(
                3L, "Urban Care Community Kitchen", "Priya Joseph", "kitchen@urbancare.org",
                "+91 97400 54321", "88, Hosur Main Rd, Koramangala, Bengaluru", "NGO-KA-2020-1120",
                "Section 8 License: U85300KA2020NPL134, FSSAI Certified", VerificationStatus.VERIFIED,
                now.minus(Duration.ofDays(120))
        ));
    }

    private void registerDirect(Ngo ngo) {
        ngos.put(ngo.id(), ngo);
    }

    public Ngo register(String name, String contactPerson, String email, String phone,
                        String address, String regNumber, String verificationDetails) {
        long id = idSeq.incrementAndGet();
        // Newly registered NGOs are ALWAYS PENDING by policy
        Ngo newNgo = new Ngo(
                id, name, contactPerson, email, phone, address, regNumber,
                verificationDetails, VerificationStatus.PENDING, Instant.now()
        );
        ngos.put(id, newNgo);
        return newNgo;
    }

    public List<Ngo> findAll() {
        return ngos.values().stream()
                .sorted(Comparator.comparing(Ngo::registeredAt).reversed())
                .toList();
    }

    public Optional<Ngo> findById(long id) {
        return Optional.ofNullable(ngos.get(id));
    }

    public Optional<Ngo> findByEmail(String email) {
        return ngos.values().stream()
                .filter(n -> n.email().equalsIgnoreCase(email.trim()))
                .findFirst();
    }

    public boolean updateStatus(long id, VerificationStatus newStatus) {
        if (!ngos.containsKey(id)) return false;
        ngos.computeIfPresent(id, (k, ngo) -> ngo.withStatus(newStatus));
        return true;
    }
}
