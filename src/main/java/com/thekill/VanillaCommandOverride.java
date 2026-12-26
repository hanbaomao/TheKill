package com.thekill;

import net.kyori.adventure.text.Component;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerLoginEvent;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VanillaCommandOverride implements Listener {
    private final TheKillPlugin plugin;

    public VanillaCommandOverride(TheKillPlugin plugin) {
        this.plugin = plugin;
    }

    private Component prefixed(String raw) {
        return TextUtil.parseWithPrefix(plugin.getMessages().getString("server-prefix", ""), raw);
    }

    private void send(CommandSender sender, String raw) {
        sender.sendMessage(prefixed(raw));
    }

    private void broadcast(String raw) {
        Bukkit.broadcast(prefixed(raw));
    }

    public void handle(CommandSender sender, String cmd, String[] args) {
        cmd = normalizeCommand(cmd);
        FileConfiguration msg = plugin.getMessages();

        if (!sender.isOp() && !sender.hasPermission("minecraft.command." + cmd)) {
            send(sender, msg.getString("vb-no-permission"));
            return;
        }

        if (args.length == 0) {
            if (cmd.equals("tempban") || cmd.equals("tempban-ip")) {
                send(sender, msg.getString("vb-usage-tempban").replace("{cmd}", cmd));
            } else {
                send(sender, msg.getString("vb-usage").replace("{cmd}", cmd));
            }
            return;
        }

        // ===== 临时封禁玩家 =====
        if (cmd.equals("tempban")) {
            if (args.length < 2) {
                send(sender, msg.getString("vb-tempban-usage-short"));
                return;
            }
            String targetArg;
            long durationMs;
            if (parseDuration(args[0]) > 0) {
                targetArg = args[1];
                durationMs = parseDuration(args[0]);
            } else if (parseDuration(args[1]) > 0) {
                targetArg = args[0];
                durationMs = parseDuration(args[1]);
            } else {
                send(sender, msg.getString("vb-invalid-duration"));
                return;
            }
            String reasonStr = args.length > 2
                    ? String.join(" ", Arrays.copyOfRange(args, 2, args.length))
                    : msg.getString("ban-reason");

            List<String> names = resolveNames(sender, targetArg);
            if (names.isEmpty()) {
                send(sender, msg.getString("player-not-found"));
                return;
            }

            Date expireDate = new Date(System.currentTimeMillis() + durationMs);
            String durationFormatted = formatDuration(durationMs);
            String coloredReason = ChatColor.translateAlternateColorCodes('&', reasonStr);

            for (String name : names) {
                Bukkit.getBanList(BanList.Type.NAME).addBan(name, coloredReason, expireDate, sender.getName());

                Player target = Bukkit.getPlayerExact(name);
                if (target != null) {
                    String kickMsg = msg.getString("tempban-message")
                            .replace("{total}", durationFormatted)
                            .replace("{remaining}", durationFormatted)
                            .replace("{reason}", reasonStr);
                    target.kick(TextUtil.parse(kickMsg));
                }
                broadcast(msg.getString("vb-broadcast-tempban")
                        .replace("{name}", name)
                        .replace("{sender}", sender.getName())
                        .replace("{time}", durationFormatted)
                        .replace("{reason}", reasonStr));
            }
            return;
        }

        // ===== 临时封禁 IP =====
        if (cmd.equals("tempban-ip")) {
            if (args.length < 2) {
                send(sender, msg.getString("vb-tempban-ip-usage-short"));
                return;
            }
            String targetArg;
            long durationMs;
            if (parseDuration(args[0]) > 0) {
                targetArg = args[1];
                durationMs = parseDuration(args[0]);
            } else if (parseDuration(args[1]) > 0) {
                targetArg = args[0];
                durationMs = parseDuration(args[1]);
            } else {
                send(sender, msg.getString("vb-invalid-duration"));
                return;
            }
            String reasonStr = args.length > 2
                    ? String.join(" ", Arrays.copyOfRange(args, 2, args.length))
                    : msg.getString("ban-reason");

            Date expireDate = new Date(System.currentTimeMillis() + durationMs);
            String durationFormatted = formatDuration(durationMs);
            String coloredReason = ChatColor.translateAlternateColorCodes('&', reasonStr);

            List<Player> targets = resolvePlayers(sender, targetArg);
            if (targets.isEmpty()) {
                if (!isIpLiteral(targetArg)) {
                    send(sender, msg.getString("vb-player-not-found-or-invalid-ip"));
                    return;
                }
                String ip = targetArg;
                String playerName = msg.getString("unknown-player");
                Player onlineWithIp = null;
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getAddress() != null && p.getAddress().getAddress() != null
                            && p.getAddress().getAddress().getHostAddress().equals(ip)) {
                        onlineWithIp = p;
                        playerName = p.getName();
                        break;
                    }
                }

                String encodedReason = playerName + "|" + coloredReason;
                Bukkit.getBanList(BanList.Type.IP).addBan(ip, encodedReason, expireDate, sender.getName());

                if (onlineWithIp != null) {
                    String kickMsg = msg.getString("tempban-ip-message")
                            .replace("{total}", durationFormatted)
                            .replace("{remaining}", durationFormatted)
                            .replace("{reason}", reasonStr)
                            .replace("{player}", playerName);
                    onlineWithIp.kick(TextUtil.parse(kickMsg));
                }
                broadcast(msg.getString("vb-broadcast-tempban-ip")
                        .replace("{ip}", ip)
                        .replace("{sender}", sender.getName())
                        .replace("{time}", durationFormatted)
                        .replace("{reason}", reasonStr));
                return;
            }

            for (Player target : targets) {
                InetSocketAddress addr = target.getAddress();
                String ip = (addr != null && addr.getAddress() != null) ? addr.getAddress().getHostAddress() : null;
                if (ip == null) continue;

                String encodedReason = target.getName() + "|" + coloredReason;
                Bukkit.getBanList(BanList.Type.IP).addBan(ip, encodedReason, expireDate, sender.getName());

                String kickMsg = msg.getString("tempban-ip-message")
                        .replace("{total}", durationFormatted)
                        .replace("{remaining}", durationFormatted)
                        .replace("{reason}", reasonStr)
                        .replace("{player}", target.getName());
                target.kick(TextUtil.parse(kickMsg));
                broadcast(msg.getString("vb-broadcast-tempban-ip")
                        .replace("{ip}", ip)
                        .replace("{sender}", sender.getName())
                        .replace("{time}", durationFormatted)
                        .replace("{reason}", reasonStr));
            }
            return;
        }

        String targetArg = args[0];
        String reasonStr = args.length > 1
                ? String.join(" ", Arrays.copyOfRange(args, 1, args.length))
                : msg.getString("ban-reason");

        if (cmd.equals("kick")) {
            List<Player> targets = resolvePlayers(sender, targetArg);
            if (targets.isEmpty()) {
                send(sender, msg.getString("vb-no-matching-player"));
                return;
            }
            for (Player target : targets) {
                String kickMsg = msg.getString("kick-message").replace("{reason}", reasonStr);
                target.kick(TextUtil.parse(kickMsg));
                broadcast(msg.getString("vb-broadcast-kick")
                        .replace("{target}", target.getName())
                        .replace("{sender}", sender.getName())
                        .replace("{reason}", reasonStr));
            }
            return;
        }

        if (cmd.equals("ban")) {
            List<String> names = resolveNames(sender, targetArg);
            if (names.isEmpty()) {
                send(sender, msg.getString("player-not-found"));
                return;
            }
            for (String name : names) {
                String banMsgStr = msg.getString("ban-message").replace("{reason}", reasonStr);
                String coloredBanMsg = ChatColor.translateAlternateColorCodes('&', banMsgStr);

                Bukkit.getBanList(BanList.Type.NAME).addBan(name, coloredBanMsg, (Date) null, sender.getName());
                Player target = Bukkit.getPlayerExact(name);
                if (target != null) target.kick(TextUtil.parse(banMsgStr));

                broadcast(msg.getString("vb-broadcast-ban")
                        .replace("{name}", name)
                        .replace("{sender}", sender.getName())
                        .replace("{reason}", reasonStr));
            }
            return;
        }

        if (cmd.equals("ban-ip")) {
            if (targetArg.startsWith("@")) {
                List<Player> targets = resolvePlayers(sender, targetArg);
                if (targets.isEmpty()) {
                    send(sender, msg.getString("vb-selector-no-match"));
                    return;
                }
                for (Player target : targets) {
                    InetSocketAddress addr = target.getAddress();
                    String ip = (addr != null && addr.getAddress() != null) ? addr.getAddress().getHostAddress() : null;
                    if (ip != null) {
                        String banIpMsgStr = msg.getString("ban-ip-message")
                                .replace("{reason}", reasonStr)
                                .replace("{player}", target.getName());
                        String coloredBanIpMsg = ChatColor.translateAlternateColorCodes('&', banIpMsgStr);
                        Bukkit.getBanList(BanList.Type.IP).addBan(ip, coloredBanIpMsg, (Date) null, sender.getName());
                        target.kick(TextUtil.parse(banIpMsgStr));
                        broadcast(msg.getString("vb-broadcast-ban-ip")
                                .replace("{ip}", ip)
                                .replace("{sender}", sender.getName()));
                    }
                }
                return;
            }

            Player targetPlayer = Bukkit.getPlayerExact(targetArg);
            if (targetPlayer != null && targetPlayer.getAddress() != null && targetPlayer.getAddress().getAddress() != null) {
                String ip = targetPlayer.getAddress().getAddress().getHostAddress();
                String banIpMsgStr = msg.getString("ban-ip-message")
                        .replace("{reason}", reasonStr)
                        .replace("{player}", targetPlayer.getName());
                String coloredBanIpMsg = ChatColor.translateAlternateColorCodes('&', banIpMsgStr);
                Bukkit.getBanList(BanList.Type.IP).addBan(ip, coloredBanIpMsg, (Date) null, sender.getName());
                targetPlayer.kick(TextUtil.parse(banIpMsgStr));
                broadcast(msg.getString("vb-broadcast-ban-ip")
                        .replace("{ip}", ip)
                        .replace("{sender}", sender.getName()));
            } else {
                String banIpMsgStr = msg.getString("ban-ip-message")
                        .replace("{reason}", reasonStr)
                        .replace("{player}", msg.getString("unknown-player"));
                String coloredBanIpMsg = ChatColor.translateAlternateColorCodes('&', banIpMsgStr);
                Bukkit.getBanList(BanList.Type.IP).addBan(targetArg, coloredBanIpMsg, (Date) null, sender.getName());
                send(sender, msg.getString("vb-ip-banned-manual").replace("{ip}", targetArg));
            }
            return;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerLogin(PlayerLoginEvent event) {
        FileConfiguration msg = plugin.getMessages();

        BanEntry<?> nameEntry = Bukkit.getBanList(BanList.Type.NAME).getBanEntry(event.getPlayer().getName());
        if (nameEntry != null && nameEntry.getExpiration() != null) {
            long now = System.currentTimeMillis();
            long exp = nameEntry.getExpiration().getTime();
            if (exp > now) {
                long remaining = exp - now;
                long total = nameEntry.getCreated() != null ? (exp - nameEntry.getCreated().getTime()) : remaining;
                String reason = nameEntry.getReason() != null ? nameEntry.getReason() : msg.getString("ban-reason");
                reason = reason.replace('§', '&');
                String kickMsg = msg.getString("tempban-message")
                        .replace("{total}", formatDuration(total))
                        .replace("{remaining}", formatDuration(remaining))
                        .replace("{reason}", reason);
                event.disallow(PlayerLoginEvent.Result.KICK_BANNED, TextUtil.parse(kickMsg));
                return;
            }
        }

        InetAddress inet = event.getAddress();
        if (inet == null) {
            try {
                if (event.getPlayer().getAddress() != null) inet = event.getPlayer().getAddress().getAddress();
            } catch (Exception ignored) {}
        }
        if (inet != null) {
            String ip = inet.getHostAddress();
            BanEntry<?> ipEntry = getIpBanEntry(ip);
            if (ipEntry != null && ipEntry.getExpiration() != null) {
                long now = System.currentTimeMillis();
                long exp = ipEntry.getExpiration().getTime();
                if (exp > now) {
                    long remaining = exp - now;
                    long total = ipEntry.getCreated() != null ? (exp - ipEntry.getCreated().getTime()) : remaining;
                    String raw = ipEntry.getReason();
                    String playerName = msg.getString("unknown-player");
                    String reason = raw != null ? raw : msg.getString("ban-reason");
                    if (raw != null) {
                        String[] parts = raw.split("\\|", 2);
                        if (parts.length == 2) {
                            playerName = parts[0];
                            reason = parts[1].replace('§', '&');
                        }
                    }
                    String kickMsg = msg.getString("tempban-ip-message")
                            .replace("{total}", formatDuration(total))
                            .replace("{remaining}", formatDuration(remaining))
                            .replace("{reason}", reason)
                            .replace("{player}", playerName);
                    event.disallow(PlayerLoginEvent.Result.KICK_BANNED, TextUtil.parse(kickMsg));
                }
            }
        }
    }

    private BanEntry<?> getIpBanEntry(String ip) {
        BanList<InetAddress> ipList = Bukkit.getBanList(BanList.Type.IP);
        BanEntry<InetAddress> entry = ipList.getBanEntry(ip);
        if (entry != null) return entry;
        try {
            InetAddress addr = InetAddress.getByName(ip);
            return ipList.getBanEntry(addr);
        } catch (Exception e) {
            return null;
        }
    }

    private String normalizeCommand(String cmd) {
        cmd = cmd.toLowerCase();
        if (cmd.startsWith("minecraft:")) cmd = cmd.substring("minecraft:".length());
        switch (cmd) {
            case "tb": return "tempban";
            case "tbi": return "tempban-ip";
            default: return cmd;
        }
    }

    private boolean isIpLiteral(String s) {
        if (s == null || s.isEmpty()) return false;
        if (s.matches("^(\\d{1,3}\\.){3}\\d{1,3}$")) {
            for (String part : s.split("\\.")) {
                try {
                    int v = Integer.parseInt(part);
                    if (v < 0 || v > 255) return false;
                } catch (NumberFormatException e) { return false; }
            }
            return true;
        }
        if (s.contains(":")) {
            try {
                return InetAddress.getByName(s) instanceof Inet6Address;
            } catch (Exception e) { return false; }
        }
        return false;
    }

    private long parseDuration(String input) {
        if (input == null || input.isEmpty()) return -1;
        long total = 0;
        Matcher matcher = Pattern.compile("(\\d+)(mo|y|w|d|h|m|s)", Pattern.CASE_INSENSITIVE).matcher(input);
        int matches = 0;
        while (matcher.find()) {
            matches++;
            long val = Long.parseLong(matcher.group(1));
            String unit = matcher.group(2).toLowerCase();
            switch (unit) {
                case "s" -> total += val * 1000L;
                case "m" -> total += val * 60L * 1000L;
                case "h" -> total += val * 3600L * 1000L;
                case "d" -> total += val * 86400L * 1000L;
                case "w" -> total += val * 604800L * 1000L;
                case "mo" -> total += val * 2592000L * 1000L;
                case "y" -> total += val * 31536000L * 1000L;
            }
        }
        if (matches == 0) {
            if (input.matches("\\d+")) return Long.parseLong(input) * 1000L;
            return -1;
        }
        return total;
    }

    private String formatDuration(long ms) {
        FileConfiguration msg = plugin.getMessages();
        if (ms <= 0) return msg.getString("duration-zero");
        long seconds = ms / 1000;
        long days = seconds / 86400; seconds %= 86400;
        long hours = seconds / 3600; seconds %= 3600;
        long minutes = seconds / 60; seconds %= 60;
        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(msg.getString("duration-day").replace("{n}", String.valueOf(days)));
        if (hours > 0) sb.append(msg.getString("duration-hour").replace("{n}", String.valueOf(hours)));
        if (minutes > 0) sb.append(msg.getString("duration-minute").replace("{n}", String.valueOf(minutes)));
        if (seconds > 0) sb.append(msg.getString("duration-second").replace("{n}", String.valueOf(seconds)));
        return sb.toString().trim();
    }

    private List<Player> resolvePlayers(CommandSender sender, String targetArg) {
        List<Player> list = new ArrayList<>();
        Player exact = Bukkit.getPlayerExact(targetArg);
        if (exact != null) {
            list.add(exact);
            return list;
        }
        if (targetArg.startsWith("@")) {
            try {
                for (Entity e : Bukkit.selectEntities(sender, targetArg)) {
                    if (e instanceof Player p) list.add(p);
                }
            } catch (Exception ignored) {}
        }
        return list;
    }

    private List<String> resolveNames(CommandSender sender, String targetArg) {
        List<String> names = new ArrayList<>();
        Player exact = Bukkit.getPlayerExact(targetArg);
        if (exact != null) {
            names.add(exact.getName());
            return names;
        }
        if (targetArg.startsWith("@")) {
            try {
                for (Entity e : Bukkit.selectEntities(sender, targetArg)) {
                    if (e instanceof Player p) names.add(p.getName());
                }
            } catch (Exception ignored) {}
            return names;
        }
        names.add(targetArg);
        return names;
    }
}