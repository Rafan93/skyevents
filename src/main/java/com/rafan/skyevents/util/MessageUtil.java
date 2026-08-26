package com.rafan.skyevents.util;

import com.rafan.skyevents.config.EventConfig;
import org.bukkit.ChatColor;

import java.util.Map;

public final class MessageUtil {

    private MessageUtil() {
    }

    public static String color(String raw) {
        return ChatColor.translateAlternateColorCodes('&', raw == null ? "" : raw);
    }

    public static String build(EventConfig config, String key, Map<String, String> placeholders) {
        String raw = config.getRawMessage(key);
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                raw = raw.replace("%" + entry.getKey() + "%", entry.getValue());
            }
        }
        return color(config.getPrefix() + raw);
    }

    public static String buildRaw(EventConfig config, String key, Map<String, String> placeholders) {
        String raw = config.getRawMessage(key);
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                raw = raw.replace("%" + entry.getKey() + "%", entry.getValue());
            }
        }
        return color(raw);
    }

    public static String formatDuration(long totalSeconds) {
        if (totalSeconds < 0) {
            totalSeconds = 0;
        }
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        if (minutes > 0) {
            return minutes + "m " + seconds + "s";
        }
        return seconds + "s";
    }
}
