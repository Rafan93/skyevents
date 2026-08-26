package com.rafan.skyevents.island;

import org.bukkit.entity.Player;

import java.util.List;

/**
 * Fallback used when BentoBox is not installed: any player standing in one of the
 * configured Skyblock worlds counts as "on their island".
 */
public class WorldIslandChecker implements IslandChecker {

    private final List<String> worlds;

    public WorldIslandChecker(List<String> worlds) {
        this.worlds = worlds;
    }

    @Override
    public boolean isOnOwnIsland(Player player) {
        return worlds.contains(player.getWorld().getName());
    }
}
