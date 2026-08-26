package com.rafan.skyevents.listeners;

import com.rafan.skyevents.config.EventConfig;
import com.rafan.skyevents.events.EventManager;
import com.rafan.skyevents.events.EventType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumSet;
import java.util.Set;

/**
 * Only awards points for crops that a player actually planted, and caps how many
 * farming points a single player can earn per event. Without this, breaking
 * naturally-generated growth (sweet berry bushes, wild bamboo, cave vines, jungle
 * cocoa) or mass-harvesting a field grown before the event started would let a
 * player farm the whole event's worth of points in seconds.
 * <p>
 * Plain crop blocks (wheat, cane, bamboo...) aren't tile entities, so they can't
 * hold their own PersistentDataContainer. Instead the "planted by a player" flag is
 * stored in the PDC of the block's chunk (which is a PersistentDataHolder and does
 * persist to disk), keyed per-position so it survives chunk unload/reload and
 * server restarts. The entry is removed again once the block is broken so this
 * doesn't grow forever as crops get replanted.
 */
public class FarmingListener implements Listener {

    /** Stem blocks aren't scored themselves, but need tracking so the fruit they grow can inherit the tag. */
    private static final Set<Material> EXTRA_TRACKED_MATERIALS = EnumSet.of(
            Material.MELON_STEM, Material.PUMPKIN_STEM, Material.BAMBOO_SAPLING
    );

    private final EventManager eventManager;
    private final EventConfig config;
    private final JavaPlugin plugin;

    public FarmingListener(EventManager eventManager, EventConfig config, JavaPlugin plugin) {
        this.eventManager = eventManager;
        this.config = config;
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Material material = block.getType();
        boolean trackable = isTrackable(material);
        // The block is about to stop existing either way, so read the flag before
        // clearing it - otherwise this would leak an entry per broken crop forever.
        boolean wasPlanted = trackable && isPlantedByPlayer(block);
        if (trackable) {
            clearPlanted(block);
        }

        if (!eventManager.isTypeActive(EventType.FARMING)) {
            return;
        }
        Double basePoints = config.getFarmingPoints(material);
        if (basePoints == null) {
            return;
        }
        if (config.isFarmingRequireFullyGrown() && !isFullyGrown(block.getBlockData())) {
            return;
        }
        if (config.isFarmingRequirePlayerPlanted() && !wasPlanted) {
            return;
        }
        awardCapped(event.getPlayer(), material, basePoints);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHarvest(PlayerHarvestBlockEvent event) {
        if (!eventManager.isTypeActive(EventType.FARMING)) {
            return;
        }
        Block block = event.getHarvestedBlock();
        Material material = block.getType();
        Double basePoints = config.getFarmingPoints(material);
        if (basePoints == null) {
            return;
        }
        if (config.isFarmingRequirePlayerPlanted() && !isPlantedByPlayer(block)) {
            return;
        }
        awardCapped(event.getPlayer(), material, basePoints);
    }

    private void awardCapped(Player player, Material material, double basePoints) {
        double cap = config.getFarmingMaxPointsPerPlayerPerEvent();
        double points = basePoints;
        if (cap > 0) {
            double already = eventManager.getActiveSession()
                    .map(session -> session.getPoints(player.getUniqueId()))
                    .orElse(0.0);
            double remaining = cap - already;
            if (remaining <= 0) {
                return;
            }
            points = Math.min(basePoints, remaining);
        }
        eventManager.awardPoints(player, EventType.FARMING, points, material.name());
    }

    // ---------------------------------------------------------------
    // "Planted by player" tracking
    // ---------------------------------------------------------------

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (isTrackable(event.getBlockPlaced().getType())) {
            markPlanted(event.getBlockPlaced());
        }
    }

    /**
     * Crops that grow in place (age up) keep their tag automatically - same block, same
     * PersistentDataContainer. Crops that grow by adding a new block (sugar cane, bamboo,
     * cactus stacking upward; melon/pumpkin sprouting fruit next to their stem) need the
     * tag propagated from the neighbour it grew from, once the growth has actually applied.
     */
    @EventHandler(ignoreCancelled = true)
    public void onGrow(BlockGrowEvent event) {
        Material futureType = event.getNewState().getType();
        if (!isTrackable(futureType)) {
            return;
        }
        Block block = event.getBlock();
        if (!hasPlantedNeighbor(block)) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (block.getType() == futureType) {
                markPlanted(block);
            }
        });
    }

    private boolean isTrackable(Material material) {
        return config.getFarmingPoints(material) != null || EXTRA_TRACKED_MATERIALS.contains(material);
    }

    private boolean hasPlantedNeighbor(Block block) {
        if (isPlantedByPlayer(block)) {
            return true;
        }
        for (BlockFace face : new BlockFace[]{BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            if (isPlantedByPlayer(block.getRelative(face))) {
                return true;
            }
        }
        return false;
    }

    private void markPlanted(Block block) {
        block.getChunk().getPersistentDataContainer().set(keyFor(block), PersistentDataType.BYTE, (byte) 1);
    }

    private void clearPlanted(Block block) {
        block.getChunk().getPersistentDataContainer().remove(keyFor(block));
    }

    private boolean isPlantedByPlayer(Block block) {
        return block.getChunk().getPersistentDataContainer().has(keyFor(block), PersistentDataType.BYTE);
    }

    /** One key per block position, namespaced under this plugin, stored on the block's chunk. */
    private NamespacedKey keyFor(Block block) {
        int localX = block.getX() & 15;
        int localZ = block.getZ() & 15;
        return new NamespacedKey(plugin, "planted_" + localX + "_" + block.getY() + "_" + localZ);
    }

    private boolean isFullyGrown(BlockData data) {
        if (data instanceof Ageable ageable) {
            return ageable.getAge() >= ageable.getMaximumAge();
        }
        return true;
    }
}
