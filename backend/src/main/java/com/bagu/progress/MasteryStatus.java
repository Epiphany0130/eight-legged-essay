package com.bagu.progress;

public enum MasteryStatus {
    UNPRACTICED,
    UNKNOWN,
    VAGUE,
    MASTERED;

    public static MasteryStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return UNPRACTICED;
        }
        return MasteryStatus.valueOf(value.trim().toUpperCase());
    }
}
