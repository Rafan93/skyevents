package com.rafan.skyevents;

import com.rafan.skyevents.commands.SkyEventsCommand;
import com.rafan.skyevents.config.EventConfig;
import com.rafan.skyevents.events.EventManager;
import com.rafan.skyevents.island.BentoBoxIslandChecker;
import com.rafan.skyevents.island.IslandChecker;
import com.rafan.skyevents.island.WorldIslandChecker;
import com.rafan.skyevents.listeners.FarmingListener;
import com.rafan.skyevents.listeners.FishingListener;
import com.rafan.skyevents.listeners.MobKillListener;
import com.rafan.skyevents.listeners.PlayerConnectionListener;
import com.rafan.skyevents.rewards.RewardManager;
import com.rafan.skyevents.scoring.RarityResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public class SkyEventsPlugin extends JavaPlugin {

    private EventConfig eventConfig;
    private EventManager eventManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        eventConfig = new EventConfig(this);

        IslandChecker islandChecker = createIslandChecker();
        RarityResolver rarityResolver = new RarityResolver(this);
        RewardManager rewardManager = new RewardManager(eventConfig);
        eventManager = new EventManager(this, eventConfig, islandChecker, rewardManager);

        Bukkit.getPluginManager().registerEvents(new FarmingListener(eventManager, eventConfig, this), this);
        Bukkit.getPluginManager().registerEvents(new FishingListener(eventManager, rarityResolver), this);
        Bukkit.getPluginManager().registerEvents(new MobKillListener(eventManager, eventConfig), this);
        Bukkit.getPluginManager().registerEvents(new PlayerConnectionListener(eventManager), this);

        PluginCommand command = getCommand("skyevent");
        if (command != null) {
            SkyEventsCommand executor = new SkyEventsCommand(this, eventManager, eventConfig);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }

        eventManager.scheduleNextAuto();
        getLogger().info("SkyEvents habilitado. Deteccion de islas: " + islandChecker.getClass().getSimpleName());
    }

    @Override
    public void onDisable() {
        if (eventManager != null) {
            eventManager.shutdown();
        }
    }

    private IslandChecker createIslandChecker() {
        if (Bukkit.getPluginManager().getPlugin("BentoBox") != null) {
            try {
                return new BentoBoxIslandChecker(getLogger());
            } catch (ReflectiveOperationException | RuntimeException ex) {
                getLogger().warning("No se pudo enlazar con BentoBox (" + ex.getMessage()
                        + "). Usando deteccion por mundo como alternativa.");
            }
        }
        return new WorldIslandChecker(eventConfig.getFallbackWorlds());
    }
}
