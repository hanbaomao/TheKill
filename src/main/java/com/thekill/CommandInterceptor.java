package com.thekill;

import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import org.bukkit.Bukkit;
import org.bukkit.command.BlockCommandSender;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.event.server.TabCompleteEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class CommandInterceptor implements Listener {
    private final TheKillPlugin plugin;

    private static final List<String> TIME_OPTIONS = Arrays.asList(
            "10m", "30m", "1h", "2h", "6h", "1d", "3d", "1w", "1mo", "1y"
    );

    public CommandInterceptor(TheKillPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(event.getPlayer().getName())) {
            return;
        }

        String message = event.getMessage();
        if (!message.startsWith("/")) return;

        String[] parts = parseArgs(message.substring(1));
        if (parts.length == 0) return;

        String rawCmd = normalize(parts[0]);
        String[] args = Arrays.copyOfRange(parts, 1, parts.length);

        String executed = findExecuteRunReplacedCommand(parts);
        if (executed != null) {
            event.setCancelled(true);
            send(event.getPlayer(), plugin.getMessages().getString("command-execute-denied", "").replace("{cmd}", executed));
            return;
        }

        if (!isReplaced(rawCmd)) return;
        event.setCancelled(true);
        plugin.getVanillaOverride().handle(event.getPlayer(), rawCmd, args);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onServerCommand(ServerCommandEvent event) {
        if (plugin.isServerPaused() && event.getSender() instanceof BlockCommandSender) {
            return;
        }

        String message = event.getCommand();
        if (message.startsWith("/")) message = message.substring(1);

        String[] parts = parseArgs(message);
        if (parts.length == 0) return;

        String rawCmd = normalize(parts[0]);
        String[] args = Arrays.copyOfRange(parts, 1, parts.length);

        String executed = findExecuteRunReplacedCommand(parts);
        if (executed != null) {
            event.setCancelled(true);
            send(event.getSender(), plugin.getMessages().getString("command-execute-denied", "").replace("{cmd}", executed));
            return;
        }

        if (!isReplaced(rawCmd)) return;
        event.setCancelled(true);
        plugin.getVanillaOverride().handle(event.getSender(), rawCmd, args);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTabComplete(TabCompleteEvent event) {
        List<String> result = buildCompletions(event.getBuffer());
        if (result == null) return;
        event.setCompletions(result);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAsyncTabComplete(AsyncTabCompleteEvent event) {
        List<String> result = buildCompletions(event.getBuffer());
        if (result == null) return;
        event.setCompletions(result);
        event.setHandled(true);
    }

    private List<String> buildCompletions(String buffer) {
        if (buffer == null) return null;

        String trimmedBuffer = buffer.startsWith("/") ? buffer.substring(1) : buffer;
        String[] parts = parseArgs(trimmedBuffer);
        if (parts.length == 0) return null;

        String rawCmd = normalize(parts[0]);
        if (!isReplaced(rawCmd)) return null;

        boolean endsWithSpace = buffer.endsWith(" ");
        int argIndex;
        String current;
        if (endsWithSpace) {
            argIndex = parts.length - 1;
            current = "";
        } else {
            argIndex = parts.length - 2;
            current = parts.length >= 2 ? parts[parts.length - 1] : "";
        }
        if (argIndex < 0) return null;

        List<String> pool = new ArrayList<>();

        if (rawCmd.equals("ban") || rawCmd.equals("kick") || rawCmd.equals("ban-ip")) {
            if (argIndex == 0) {
                pool.addAll(playerAndSelectorPool());
            }
        } else if (rawCmd.equals("tempban") || rawCmd.equals("tempban-ip")) {
            if (argIndex == 0) {
                pool.addAll(playerAndSelectorPool());
            } else if (argIndex == 1) {
                pool.addAll(TIME_OPTIONS);
            }
        }

        List<String> result = new ArrayList<>();
        if (current.isEmpty()) {
            result.addAll(pool);
        } else {
            String lower = current.toLowerCase();
            for (String s : pool) {
                if (s.toLowerCase().startsWith(lower)) {
                    result.add(s);
                }
            }
        }
        return result;
    }

    private List<String> playerAndSelectorPool() {
        List<String> list = new ArrayList<>();
        list.add("@a");
        list.add("@p");
        list.add("@r");
        list.add("@s");
        for (Player p : Bukkit.getOnlinePlayers()) {
            list.add(p.getName());
        }
        return list;
    }

    private String[] parseArgs(String message) {
        String trimmed = message.trim();
        if (trimmed.isEmpty()) return new String[0];
        String[] raw = trimmed.split("\\s+");
        List<String> list = new ArrayList<>();
        for (String s : raw) {
            if (!s.isEmpty()) list.add(s);
        }
        return list.toArray(new String[0]);
    }

    private String normalize(String cmd) {
        cmd = cmd.toLowerCase();
        if (cmd.startsWith("minecraft:")) cmd = cmd.substring("minecraft:".length());
        switch (cmd) {
            case "tb": return "tempban";
            case "tbi": return "tempban-ip";
            default: return cmd;
        }
    }

    private String findExecuteRunReplacedCommand(String[] parts) {
        if (parts.length < 2) return null;
        if (!parts[0].equalsIgnoreCase("execute")) return null;
        for (int i = 1; i < parts.length - 1; i++) {
            if (parts[i].equalsIgnoreCase("run")) {
                String cmd = normalize(parts[i + 1]);
                if (isReplaced(cmd)) return cmd;
            }
        }
        return null;
    }

    private boolean isReplaced(String cmd) {
        List<String> list = plugin.getConfig().getStringList("replacement-commands");
        for (String s : list) {
            if (s == null) continue;
            if (normalize(s).equals(cmd)) return true;
        }
        return false;
    }

    private void send(CommandSender sender, String raw) {
        sender.sendMessage(TextUtil.parseWithPrefix(
                plugin.getMessages().getString("server-prefix", ""), raw));
    }
}