package com.rafan.skyevents.island;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Talks to BentoBox purely via reflection so this plugin never has to compile against
 * (and pin) a specific BentoBox jar version. BentoBox's manager methods have changed
 * shape (Island vs Optional&lt;Island&gt;) across releases; this handles both.
 *
 * If BentoBox's classes/methods don't match what we expect at runtime, the constructor
 * throws and the caller (SkyEventsPlugin) falls back to {@link WorldIslandChecker}.
 */
public class BentoBoxIslandChecker implements IslandChecker {

    private final Logger logger;
    private final Object bentoBoxInstance;
    private final Object islandsManager;
    private final Method islandLookupMethod;

    public BentoBoxIslandChecker(Logger logger) throws ReflectiveOperationException {
        this.logger = logger;

        Plugin bentoBoxPlugin = Bukkit.getPluginManager().getPlugin("BentoBox");
        if (bentoBoxPlugin == null) {
            throw new IllegalStateException("BentoBox no esta cargado.");
        }

        Class<?> bentoBoxClass = Class.forName("world.bentobox.bentobox.BentoBox");
        Method getInstance = bentoBoxClass.getMethod("getInstance");
        this.bentoBoxInstance = getInstance.invoke(null);

        Method getIslands = bentoBoxClass.getMethod("getIslands");
        this.islandsManager = getIslands.invoke(bentoBoxInstance);

        Method lookup;
        try {
            lookup = islandsManager.getClass().getMethod("getProtectedIslandAt", Location.class);
        } catch (NoSuchMethodException ex) {
            lookup = islandsManager.getClass().getMethod("getIslandAt", Location.class);
        }
        this.islandLookupMethod = lookup;
    }

    @Override
    public boolean isOnOwnIsland(Player player) {
        try {
            Object result = islandLookupMethod.invoke(islandsManager, player.getLocation());
            Object island = unwrapOptional(result);
            if (island == null) {
                return false;
            }
            return isMemberOrOwner(island, player.getUniqueId());
        } catch (ReflectiveOperationException | RuntimeException ex) {
            logger.warning("Fallo comprobando la isla de " + player.getName() + " via BentoBox: " + ex.getMessage());
            return false;
        }
    }

    private Object unwrapOptional(Object result) throws ReflectiveOperationException {
        if (result instanceof Optional<?> optional) {
            return optional.orElse(null);
        }
        return result;
    }

    private boolean isMemberOrOwner(Object island, UUID uuid) throws ReflectiveOperationException {
        try {
            Method getOwner = island.getClass().getMethod("getOwner");
            Object owner = getOwner.invoke(island);
            if (uuid.equals(owner)) {
                return true;
            }
        } catch (NoSuchMethodException ignored) {
            // some versions may not expose getOwner(); fall through to member set check
        }

        try {
            Method getMemberSet = island.getClass().getMethod("getMemberSet");
            Object members = getMemberSet.invoke(island);
            if (members instanceof Collection<?> collection) {
                return collection.contains(uuid);
            }
        } catch (NoSuchMethodException ignored) {
            // no member set available either
        }

        return false;
    }
}
