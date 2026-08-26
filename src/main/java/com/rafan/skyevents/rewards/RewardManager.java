package com.rafan.skyevents.rewards;

import com.rafan.skyevents.config.EventConfig;
import org.bukkit.Bukkit;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class RewardManager {

    private final EventConfig config;

    public RewardManager(EventConfig config) {
        this.config = config;
    }

    /** Must be called on the main server thread. */
    public void giveRewards(List<Map.Entry<UUID, Double>> ranking) {
        int rank = 1;
        for (Map.Entry<UUID, Double> entry : ranking) {
            if (rank > 5) {
                break;
            }
            String name = Bukkit.getOfflinePlayer(entry.getKey()).getName();
            if (name != null) {
                for (String command : config.getRewardCommands(rank)) {
                    String parsed = command.replace("%player%", name);
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
                }
            }
            rank++;
        }
    }
}
