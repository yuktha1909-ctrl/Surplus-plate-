package org.rescue.model;

public enum VerificationStatus {
    PENDING("Pending Verification", "badge-pending"),
    VERIFIED("Verified NGO", "badge-verified"),
    REJECTED("Verification Rejected", "badge-rejected");

    private final String displayName;
    private final String cssClass;

    VerificationStatus(String displayName, String cssClass) {
        this.displayName = displayName;
        this.cssClass = cssClass;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getCssClass() {
        return cssClass;
    }
}
