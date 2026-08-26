package com.rafan.skyevents.listeners;

import com.rafan.skyevents.events.EventManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerConnectionListener implements Listener {

    private final EventManager eventManager;

    public PlayerConnectionListener(EventManager eventManager) {
        this.eventManager = eventManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        eventManager.onPlayerJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        eventManager.onPlayerQuit(event.getPlayer());
    }
}
