package com.rafan.skyevents.events;

public enum EventType {
    FARMING("Cultivos", "farming"),
    FISHING("Pesca", "fishing"),
    MOB_KILLING("Caza de mobs", "mob_killing");

    private final String displayName;
    private final String configKey;

    EventType(String displayName, String configKey) {
        this.displayName = displayName;
        this.configKey = configKey;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getConfigKey() {
        return configKey;
    }

    public static EventType fromString(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toUpperCase().replace('-', '_');
        for (EventType type : values()) {
            if (type.name().equals(normalized) || type.configKey.equalsIgnoreCase(value)) {
                return type;
            }
        }
        return null;
    }
}
