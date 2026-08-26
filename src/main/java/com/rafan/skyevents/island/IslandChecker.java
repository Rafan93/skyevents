package com.rafan.skyevents.island;

import org.bukkit.entity.Player;

public interface IslandChecker {

    /**
     * @return true if the player is currently standing on an island they own or are a member of.
     */
    boolean isOnOwnIsland(Player player);
}
