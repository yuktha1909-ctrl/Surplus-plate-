package org.rescue.model;

public enum TaskStatus {
    AVAILABLE("Available for Pickup", "status-available"),
    ACCEPTED("Accepted by Volunteer", "status-accepted"),
    PICKED_UP("Picked Up - In Transit", "status-transit"),
    DELIVERED("Delivered & Completed", "status-delivered");

    private final String label;
    private final String cssClass;

    TaskStatus(String label, String cssClass) {
        this.label = label;
        this.cssClass = cssClass;
    }

    public String getLabel() {
        return label;
    }

    public String getCssClass() {
        return cssClass;
    }
}
