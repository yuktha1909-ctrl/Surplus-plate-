package org.rescue.model;

import java.time.Instant;

/**
 * Real-time notification model.
 */
public record AppNotification(
        long id,
        String type,
        String title,
        String message,
        String targetRole,
        String linkUrl,
        Instant timestamp,
        boolean read
) {
    public AppNotification asRead() {
        return new AppNotification(id, type, title, message, targetRole, linkUrl, timestamp, true);
    }
}
