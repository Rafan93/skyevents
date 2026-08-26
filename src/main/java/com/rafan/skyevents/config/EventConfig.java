package com.rafan.skyevents.config;

import com.rafan.skyevents.events.EventType;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Thin typed wrapper around config.yml. Re-read via {@link #reload()} on /skyevent reload.
 */
public class EventConfig {

    private final JavaPlugin plugin;

    private List<String> fallbackWorlds;
    private boolean autoScheduleEnabled;
    private int minIntervalMinutes;
    private int maxIntervalMinutes;
    private int eventDurationMinutes;
    private List<Integer> warningTimesSeconds;
    private List<EventType> enabledEventTypes;

    private boolean farmingRequireFullyGrown;
    private boolean farmingRequirePlayerPlanted;
    private double farmingMaxPointsPerPlayerPerEvent;
    private final Map<Material, Double> farmingPoints = new EnumMap<>(Material.class);

    private double mobDefaultPoints;
    private final Map<EntityType, Double> mobPoints = new EnumMap<>(EntityType.class);

    private double fishingDefaultPoints;

    public EventConfig(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        FileConfiguration cfg = plugin.getConfig();

        fallbackWorlds = cfg.getStringList("general.fallback-worlds");
        autoScheduleEnabled = cfg.getBoolean("general.auto-schedule.enabled", true);
        minIntervalMinutes = cfg.getInt("general.auto-schedule.min-interval-minutes", 45);
        maxIntervalMinutes = Math.max(minIntervalMinutes, cfg.getInt("general.auto-schedule.max-interval-minutes", 90));
        eventDurationMinutes = Math.max(1, cfg.getInt("general.event-duration-minutes", 10));
        warningTimesSeconds = cfg.getIntegerList("general.warning-times-seconds");

        enabledEventTypes = new ArrayList<>();
        for (String raw : cfg.getStringList("general.enabled-event-types")) {
            EventType type = EventType.fromString(raw);
            if (type != null) {
                enabledEventTypes.add(type);
            } else {
                plugin.getLogger().warning("Tipo de evento desconocido en config.yml: " + raw);
            }
        }
        if (enabledEventTypes.isEmpty()) {
            enabledEventTypes.addAll(List.of(EventType.values()));
        }

        farmingRequireFullyGrown = cfg.getBoolean("points.farming.require-fully-grown", true);
        farmingRequirePlayerPlanted = cfg.getBoolean("points.farming.require-player-planted", true);
        farmingMaxPointsPerPlayerPerEvent = cfg.getDouble("points.farming.max-points-per-player-per-event", 60);
        farmingPoints.clear();
        ConfigurationSection farmingSection = cfg.getConfigurationSection("points.farming.materials");
        if (farmingSection != null) {
            for (String key : farmingSection.getKeys(false)) {
                Material material = Material.matchMaterial(key);
                if (material != null) {
                    farmingPoints.put(material, farmingSection.getDouble(key));
                } else {
                    plugin.getLogger().warning("Material desconocido en points.farming.materials: " + key);
                }
            }
        }

        mobDefaultPoints = cfg.getDouble("points.mob_killing.default", 1);
        mobPoints.clear();
        ConfigurationSection mobSection = cfg.getConfigurationSection("points.mob_killing.entities");
        if (mobSection != null) {
            for (String key : mobSection.getKeys(false)) {
                try {
                    EntityType type = EntityType.valueOf(key.toUpperCase());
                    mobPoints.put(type, mobSection.getDouble(key));
                } catch (IllegalArgumentException ex) {
                    plugin.getLogger().warning("Entidad desconocida en points.mob_killing.entities: " + key);
                }
            }
        }

        fishingDefaultPoints = cfg.getDouble("points.fishing.default-points", 1);
    }

    public List<String> getFallbackWorlds() {
        return fallbackWorlds;
    }

    public boolean isAutoScheduleEnabled() {
        return autoScheduleEnabled;
    }

    public int getMinIntervalMinutes() {
        return minIntervalMinutes;
    }

    public int getMaxIntervalMinutes() {
        return maxIntervalMinutes;
    }

    public int getEventDurationMinutes() {
        return eventDurationMinutes;
    }

    public List<Integer> getWarningTimesSeconds() {
        return warningTimesSeconds;
    }

    public List<EventType> getEnabledEventTypes() {
        return enabledEventTypes;
    }

    public boolean isFarmingRequireFullyGrown() {
        return farmingRequireFullyGrown;
    }

    public boolean isFarmingRequirePlayerPlanted() {
        return farmingRequirePlayerPlanted;
    }

    /** 0 (or less) means unlimited. */
    public double getFarmingMaxPointsPerPlayerPerEvent() {
        return farmingMaxPointsPerPlayerPerEvent;
    }

    /** Returns null if the material does not award farming points at all. */
    public Double getFarmingPoints(Material material) {
        return farmingPoints.get(material);
    }

    public double getMobPoints(EntityType type) {
        return mobPoints.getOrDefault(type, mobDefaultPoints);
    }

    public double getFishingDefaultPoints() {
        return fishingDefaultPoints;
    }

    public List<String> getRewardCommands(int rank) {
        return plugin.getConfig().getStringList("rewards.top" + rank);
    }

    public String getRawMessage(String key) {
        return plugin.getConfig().getString("messages." + key, "");
    }

    public String getPrefix() {
        return plugin.getConfig().getString("messages.prefix", "");
    }
}
