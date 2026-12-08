package org.rescue.model;

import java.time.Instant;

/**
 * Pickup and Delivery Task lifecycle model.
 */
public record PickupTask(
        long id,
        long listingId,
        String foodTitle,
        String donorName,
        String pickupAddress,
        double pickupLat,
        double pickupLng,
        String destinationName,
        String destinationAddress,
        int portions,
        String storageInstructions,
        Instant deadline,
        TaskStatus status,
        Long volunteerId,
        String volunteerName,
        String qrCodeToken,
        String qrCodeBase64,
        Instant acceptedAt,
        Instant pickedUpAt,
        Instant deliveredAt
) {
    public PickupTask accept(long volId, String volName) {
        return new PickupTask(
                id, listingId, foodTitle, donorName, pickupAddress, pickupLat, pickupLng,
                destinationName, destinationAddress, portions, storageInstructions, deadline,
                TaskStatus.ACCEPTED, volId, volName, qrCodeToken, qrCodeBase64, Instant.now(), null, null
        );
    }

    public PickupTask markPickedUp() {
        return new PickupTask(
                id, listingId, foodTitle, donorName, pickupAddress, pickupLat, pickupLng,
                destinationName, destinationAddress, portions, storageInstructions, deadline,
                TaskStatus.PICKED_UP, volunteerId, volunteerName, qrCodeToken, qrCodeBase64,
                acceptedAt, Instant.now(), null
        );
    }

    public PickupTask markDelivered() {
        return new PickupTask(
                id, listingId, foodTitle, donorName, pickupAddress, pickupLat, pickupLng,
                destinationName, destinationAddress, portions, storageInstructions, deadline,
                TaskStatus.DELIVERED, volunteerId, volunteerName, qrCodeToken, qrCodeBase64,
                acceptedAt, pickedUpAt != null ? pickedUpAt : Instant.now(), Instant.now()
        );
    }

    public boolean isCompleted() {
        return status == TaskStatus.DELIVERED;
    }
}
