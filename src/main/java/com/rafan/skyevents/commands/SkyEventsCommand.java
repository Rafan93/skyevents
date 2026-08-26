package com.rafan.skyevents.commands;

import com.rafan.skyevents.config.EventConfig;
import com.rafan.skyevents.events.EventManager;
import com.rafan.skyevents.events.EventSession;
import com.rafan.skyevents.events.EventType;
import com.rafan.skyevents.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class SkyEventsCommand implements CommandExecutor, TabCompleter {

    private final JavaPlugin plugin;
    private final EventManager eventManager;
    private final EventConfig config;

    public SkyEventsCommand(JavaPlugin plugin, EventManager eventManager, EventConfig config) {
        this.plugin = plugin;
        this.eventManager = eventManager;
        this.config = config;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return showTop(sender);
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "start" -> {
                if (!requirePermission(sender, "skyevents.admin")) return true;
                EventType type = args.length > 1 ? EventType.fromString(args[1]) : null;
                if (args.length > 1 && type == null) {
                    sender.sendMessage(MessageUtil.build(config, "unknown-type", Map.of()));
                    return true;
                }
                if (type == null) {
                    List<EventType> enabled = config.getEnabledEventTypes();
                    type = enabled.get((int) (Math.random() * enabled.size()));
                }
                boolean started = eventManager.startEvent(type);
                if (!started) {
                    EventType current = eventManager.getActiveSession().map(EventSession::getType).orElse(type);
                    sender.sendMessage(MessageUtil.build(config, "event-already-active", Map.of("type", current.getDisplayName())));
                } else {
                    sender.sendMessage(MessageUtil.build(config, "event-force-started", Map.of("type", type.getDisplayName())));
                }
                return true;
            }
            case "stop" -> {
                if (!requirePermission(sender, "skyevents.admin")) return true;
                if (!eventManager.hasActiveEvent()) {
                    sender.sendMessage(MessageUtil.build(config, "no-active-event", Map.of()));
                    return true;
                }
                eventManager.endEvent(true);
                sender.sendMessage(MessageUtil.build(config, "event-force-stopped", Map.of()));
                return true;
            }
            case "reload" -> {
                if (!requirePermission(sender, "skyevents.admin")) return true;
                plugin.reloadConfig();
                config.reload();
                sender.sendMessage(MessageUtil.build(config, "reload-success", Map.of()));
                return true;
            }
            case "top" -> {
                return showTop(sender);
            }
            default -> {
                sender.sendMessage(MessageUtil.build(config, "unknown-type", Map.of()));
                return true;
            }
        }
    }

    private boolean showTop(CommandSender sender) {
        if (!requirePermission(sender, "skyevents.use")) return true;
        var sessionOpt = eventManager.getActiveSession();
        if (sessionOpt.isEmpty()) {
            sender.sendMessage(MessageUtil.build(config, "no-active-event", Map.of()));
            return true;
        }
        EventSession session = sessionOpt.get();
        sender.sendMessage(MessageUtil.build(config, "top-header", Map.of("type", session.getType().getDisplayName())));
        List<Map.Entry<UUID, Double>> ranking = session.getRanking();
        if (ranking.isEmpty()) {
            sender.sendMessage(MessageUtil.build(config, "event-end-empty", Map.of()));
            return true;
        }
        int rank = 1;
        for (Map.Entry<UUID, Double> entry : ranking) {
            if (rank > 10) break;
            OfflinePlayer offline = Bukkit.getOfflinePlayer(entry.getKey());
            String name = offline.getName() == null ? "?" : offline.getName();
            sender.sendMessage(MessageUtil.build(config, "event-end-rank", Map.of(
                    "rank", String.valueOf(rank),
                    "player", name,
                    "points", formatPoints(entry.getValue())
            )));
            rank++;
        }
        return true;
    }

    private boolean requirePermission(CommandSender sender, String permission) {
        if (!sender.hasPermission(permission)) {
            sender.sendMessage(MessageUtil.build(config, "no-permission", Map.of()));
            return false;
        }
        return true;
    }

    private static String formatPoints(double points) {
        if (points == Math.floor(points)) {
            return String.valueOf((long) points);
        }
        return String.valueOf(points);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("start", "stop", "top", "reload").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("start")) {
            return List.of("farming", "fishing", "mob_killing").stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return List.of();
    }
}
