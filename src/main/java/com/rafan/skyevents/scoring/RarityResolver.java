package com.rafan.skyevents.scoring;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Resolves how many points a fished item is worth. Tiers are evaluated in the order
 * they appear in config.yml (points.fishing.rarities); the first match wins. Matching
 * supports vanilla materials out of the box, plus display-name/lore regexes so this can
 * be adapted to a server's own custom-fish plugin without touching code - just point the
 * regex at however that plugin marks rarity (name, lore, stars, etc).
 */
public class RarityResolver {

    private final JavaPlugin plugin;
    private final List<Tier> tiers = new ArrayList<>();
    private double defaultPoints;

    public RarityResolver(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        tiers.clear();
        defaultPoints = plugin.getConfig().getDouble("points.fishing.default-points", 1);

        List<?> rawList = plugin.getConfig().getList("points.fishing.rarities");
        if (rawList == null) {
            return;
        }
        for (Object raw : rawList) {
            if (!(raw instanceof java.util.Map<?, ?> map)) {
                continue;
            }
            ConfigurationSection section = toSection(map);
            String name = section.getString("name", "?");
            double points = section.getDouble("points", 0);

            Set<Material> materials = EnumSet.noneOf(Material.class);
            for (String matName : section.getStringList("materials")) {
                Material material = Material.matchMaterial(matName);
                if (material != null) {
                    materials.add(material);
                } else {
                    plugin.getLogger().warning("Material desconocido en points.fishing.rarities (" + name + "): " + matName);
                }
            }

            Pattern displayNameRegex = compileOrNull(section.getString("display-name-regex"));
            Pattern loreRegex = compileOrNull(section.getString("lore-regex"));

            tiers.add(new Tier(name, points, materials, displayNameRegex, loreRegex));
        }
    }

    public RarityTier resolve(ItemStack item) {
        if (item == null) {
            return new RarityTier("Desconocido", defaultPoints);
        }
        ItemMeta meta = item.getItemMeta();
        String displayName = meta != null && meta.hasDisplayName() ? ChatColor.stripColor(meta.getDisplayName()) : "";
        List<String> lore = meta != null && meta.hasLore() ? meta.getLore() : List.of();

        for (Tier tier : tiers) {
            if (tier.materials.contains(item.getType())) {
                return new RarityTier(tier.name, tier.points);
            }
            if (tier.displayNameRegex != null && tier.displayNameRegex.matcher(displayName).matches()) {
                return new RarityTier(tier.name, tier.points);
            }
            if (tier.loreRegex != null && lore != null) {
                for (String line : lore) {
                    if (tier.loreRegex.matcher(ChatColor.stripColor(line)).matches()) {
                        return new RarityTier(tier.name, tier.points);
                    }
                }
            }
        }
        return new RarityTier(item.getType().name(), defaultPoints);
    }

    private static Pattern compileOrNull(String regex) {
        if (regex == null || regex.isBlank()) {
            return null;
        }
        return Pattern.compile(regex);
    }

    private static ConfigurationSection toSection(java.util.Map<?, ?> map) {
        org.bukkit.configuration.MemoryConfiguration memory = new org.bukkit.configuration.MemoryConfiguration();
        return memory.createSection("tier", map);
    }

    private record Tier(String name, double points, Set<Material> materials, Pattern displayNameRegex, Pattern loreRegex) {
    }
}
