package com.rafan.skyevents.events;

import com.rafan.skyevents.config.EventConfig;
import com.rafan.skyevents.island.IslandChecker;
import com.rafan.skyevents.rewards.RewardManager;
import com.rafan.skyevents.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class EventManager {

    private final JavaPlugin plugin;
    private final EventConfig config;
    private final IslandChecker islandChecker;
    private final RewardManager rewardManager;
    private final Random random = new Random();

    private EventSession activeSession;
    private BossBar bossBar;
    private BukkitTask tickTask;
    private BukkitTask scheduleTask;

    public EventManager(JavaPlugin plugin, EventConfig config, IslandChecker islandChecker, RewardManager rewardManager) {
        this.plugin = plugin;
        this.config = config;
        this.islandChecker = islandChecker;
        this.rewardManager = rewardManager;
    }

    public Optional<EventSession> getActiveSession() {
        return Optional.ofNullable(activeSession);
    }

    public boolean hasActiveEvent() {
        return activeSession != null;
    }

    public boolean isTypeActive(EventType type) {
        return activeSession != null && activeSession.getType() == type;
    }

    public BossBar getBossBar() {
        return bossBar;
    }

    // ---------------------------------------------------------------
    // Scheduling
    // ---------------------------------------------------------------

    public void scheduleNextAuto() {
        cancelScheduleTask();
        if (!config.isAutoScheduleEnabled()) {
            return;
        }
        int min = config.getMinIntervalMinutes();
        int max = config.getMaxIntervalMinutes();
        int delayMinutes = min >= max ? min : ThreadLocalRandom.current().nextInt(min, max + 1);
        long delayTicks = delayMinutes * 60L * 20L;
        scheduleTask = Bukkit.getScheduler().runTaskLater(plugin, () -> startEvent(pickRandomType()), delayTicks);
    }

    private EventType pickRandomType() {
        List<EventType> enabled = config.getEnabledEventTypes();
        return enabled.get(random.nextInt(enabled.size()));
    }

    private void cancelScheduleTask() {
        if (scheduleTask != null) {
            scheduleTask.cancel();
            scheduleTask = null;
        }
    }

    // ---------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------

    public boolean startEvent(EventType type) {
        if (activeSession != null) {
            return false;
        }
        cancelScheduleTask();

        long durationMillis = config.getEventDurationMinutes() * 60L * 1000L;
        activeSession = new EventSession(type, durationMillis, config.getWarningTimesSeconds());

        bossBar = Bukkit.createBossBar("", BarColor.BLUE, BarStyle.SOLID);
        for (Player online : Bukkit.getOnlinePlayers()) {
            bossBar.addPlayer(online);
        }
        bossBar.setVisible(true);

        Bukkit.broadcastMessage(MessageUtil.build(config, "event-start", Map.of(
                "type", type.getDisplayName(),
                "duration", String.valueOf(config.getEventDurationMinutes())
        )));

        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 0L, 20L);
        return true;
    }

    private void tick() {
        if (activeSession == null) {
            return;
        }
        if (activeSession.isExpired()) {
            endEvent(false);
            return;
        }

        long remainingSeconds = activeSession.getRemainingMillis() / 1000L;
        double fraction = activeSession.getTotalDurationMillis() <= 0 ? 0
                : (double) activeSession.getRemainingMillis() / activeSession.getTotalDurationMillis();
        bossBar.setProgress(Math.max(0, Math.min(1, fraction)));
        bossBar.setTitle(buildBossBarTitle(remainingSeconds));

        int dueWarning = activeSession.pollDueWarningSeconds();
        if (dueWarning >= 0) {
            Bukkit.broadcastMessage(MessageUtil.build(config, "event-warning", Map.of(
                    "type", activeSession.getType().getDisplayName(),
                    "time", MessageUtil.formatDuration(dueWarning)
            )));
        }
    }

    private String buildBossBarTitle(long remainingSeconds) {
        List<Map.Entry<UUID, Double>> ranking = activeSession.getRanking();
        String leaderPart;
        if (ranking.isEmpty()) {
            leaderPart = "sin puntuaciones aun";
        } else {
            Map.Entry<UUID, Double> leader = ranking.get(0);
            String name = Bukkit.getOfflinePlayer(leader.getKey()).getName();
            leaderPart = (name == null ? "?" : name) + " (" + formatPoints(leader.getValue()) + " pts)";
        }
        return MessageUtil.color("&b" + activeSession.getType().getDisplayName() + " &7| &e"
                + MessageUtil.formatDuration(remainingSeconds) + " &7| &6Lider: &f" + leaderPart);
    }

    public void endEvent(boolean manual) {
        if (activeSession == null) {
            return;
        }
        EventType type = activeSession.getType();
        List<Map.Entry<UUID, Double>> ranking = activeSession.getRanking();

        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }

        Bukkit.broadcastMessage(MessageUtil.build(config, "event-end-header", Map.of(
                "type", type.getDisplayName()
        )));
        if (ranking.isEmpty()) {
            Bukkit.broadcastMessage(MessageUtil.build(config, "event-end-empty", Map.of()));
        } else {
            int rank = 1;
            for (Map.Entry<UUID, Double> entry : ranking) {
                if (rank > 5) {
                    break;
                }
                OfflinePlayer offline = Bukkit.getOfflinePlayer(entry.getKey());
                String name = offline.getName() == null ? "?" : offline.getName();
                Bukkit.broadcastMessage(MessageUtil.build(config, "event-end-rank", Map.of(
                        "rank", String.valueOf(rank),
                        "player", name,
                        "points", formatPoints(entry.getValue())
                )));
                rank++;
            }
        }

        rewardManager.giveRewards(ranking);

        activeSession = null;
        scheduleNextAuto();
    }

    // ---------------------------------------------------------------
    // Scoring
    // ---------------------------------------------------------------

    public void awardPoints(Player player, EventType type, double points, String detail) {
        if (!isTypeActive(type) || points <= 0) {
            return;
        }
        if (!islandChecker.isOnOwnIsland(player)) {
            return;
        }
        activeSession.addPoints(player.getUniqueId(), points);
        player.sendActionBar(MessageUtil.buildRaw(config, "points-gained", Map.of(
                "points", formatPoints(points),
                "detail", detail
        )));
    }

    private static String formatPoints(double points) {
        if (points == Math.floor(points)) {
            return String.valueOf((long) points);
        }
        return String.valueOf(points);
    }

    // ---------------------------------------------------------------
    // Player connection hooks
    // ---------------------------------------------------------------

    public void onPlayerJoin(Player player) {
        if (bossBar != null) {
            bossBar.addPlayer(player);
        }
    }

    public void onPlayerQuit(Player player) {
        if (bossBar != null) {
            bossBar.removePlayer(player);
        }
    }

    public void shutdown() {
        cancelScheduleTask();
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        if (bossBar != null) {
            bossBar.removeAll();
            bossBar = null;
        }
        activeSession = null;
    }
}
