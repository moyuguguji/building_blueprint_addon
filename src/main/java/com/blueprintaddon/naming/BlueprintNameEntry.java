package com.blueprintaddon.naming;

public record BlueprintNameEntry(String nameKey, String displayName) {
    public static final BlueprintNameEntry EMPTY = new BlueprintNameEntry("", "");

    public BlueprintNameEntry {
        nameKey = BlueprintNameHelper.normalizeText(nameKey);
        displayName = BlueprintNameHelper.normalizeText(displayName);
    }

    public boolean isEmpty() {
        return this.nameKey.isEmpty() && this.displayName.isEmpty();
    }

    public boolean hasKey() {
        return !this.nameKey.isEmpty();
    }

    public boolean hasDisplayName() {
        return !this.displayName.isEmpty();
    }
}
