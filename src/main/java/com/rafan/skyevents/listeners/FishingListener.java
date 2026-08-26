package com.rafan.skyevents.listeners;

import com.rafan.skyevents.events.EventManager;
import com.rafan.skyevents.events.EventType;
import com.rafan.skyevents.scoring.RarityResolver;
import com.rafan.skyevents.scoring.RarityTier;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;

public class FishingListener implements Listener {

    private final EventManager eventManager;
    private final RarityResolver rarityResolver;

    public FishingListener(EventManager eventManager, RarityResolver rarityResolver) {
        this.eventManager = eventManager;
        this.rarityResolver = rarityResolver;
    }

    @EventHandler(ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
            return;
        }
        if (!eventManager.isTypeActive(EventType.FISHING)) {
            return;
        }
        if (!(event.getCaught() instanceof Item caughtItem)) {
            return;
        }
        ItemStack stack = caughtItem.getItemStack();
        RarityTier tier = rarityResolver.resolve(stack);
        eventManager.awardPoints(event.getPlayer(), EventType.FISHING, tier.points(), tier.name());
    }
}
