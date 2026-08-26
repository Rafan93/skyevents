package com.rafan.skyevents.listeners;

import com.rafan.skyevents.config.EventConfig;
import com.rafan.skyevents.events.EventManager;
import com.rafan.skyevents.events.EventType;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;

public class MobKillListener implements Listener {

    private final EventManager eventManager;
    private final EventConfig config;

    public MobKillListener(EventManager eventManager, EventConfig config) {
        this.eventManager = eventManager;
        this.config = config;
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        if (!eventManager.isTypeActive(EventType.MOB_KILLING)) {
            return;
        }
        if (event.getEntity() instanceof Player) {
            return;
        }
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        EntityType type = event.getEntityType();
        double points = config.getMobPoints(type);

        // TODO (integracion Pecces): Pecces es el plugin de spawners del server.
        // Endermans, magma cubes, blazes y esqueletos ya se subieron +0.25 en
        // config.yml porque hay spawners de estos mobs y sin eso era demasiado
        // pay-to-win. Si aun asi haria falta diferenciar un kill "de spawner"
        // de uno salvaje, la forma tipica es marcar el mob en el
        // CreatureSpawnEvent cuando spawnReason == SpawnReason.SPAWNER (o con
        // la metadata/API que exponga Pecces) y leerla aqui, por ejemplo:
        //
        // if (event.getEntity().hasMetadata("pecces_spawner")) {
        //     points *= config.getPeccesSpawnerMultiplier(); // añadir en EventConfig,
        //     // leyendo points.integrations.pecces.spawner-kill-multiplier
        // }

        // TODO (integracion /aventura): si el comando /aventura mete al jugador
        // en un mundo o instancia aparte, aqui se puede leer ese mundo
        // (killer.getWorld().getName()) o el permiso que dé ese plugin para
        // excluir esos kills del evento o aplicarles su propio multiplicador,
        // por ejemplo:
        //
        // if (killer.getWorld().getName().equals(config.getAventuraWorldName())) {
        //     points *= config.getAventuraPointsMultiplier(); // añadir en EventConfig,
        //     // leyendo points.integrations.aventura.*
        // }

        eventManager.awardPoints(killer, EventType.MOB_KILLING, points, type.name());
    }
}
