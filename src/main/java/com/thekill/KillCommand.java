package com.thekill;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.command.BlockCommandSender;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;

import java.io.File;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.UUID;

public class KillCommand implements CommandExecutor, TabCompleter {
    private final TheKillPlugin plugin;

    public KillCommand(TheKillPlugin plugin) {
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

    private String joinList(List<String> list) {
        FileConfiguration msg = plugin.getMessages();
        if (list.isEmpty()) return msg.getString("list-empty", "");
        return String.join(msg.getString("list-separator", ""), list);
    }

    private void log(String key, String... pairs) {
        FileConfiguration msg = plugin.getMessages();
        String text = msg.getString(key, "");
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            text = text.replace(pairs[i], pairs[i + 1]);
        }
        Bukkit.getLogger().info("[TheKill] " + text);
    }

    private void logWarn(String key, String... pairs) {
        FileConfiguration msg = plugin.getMessages();
        String text = msg.getString(key, "");
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            text = text.replace(pairs[i], pairs[i + 1]);
        }
        Bukkit.getLogger().warning("[TheKill] " + text);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof BlockCommandSender) return true;

        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String cat = args[0].toLowerCase();
        String act = args.length > 1 ? args[1].toLowerCase() : "";
        boolean isConsole = sender instanceof ConsoleCommandSender;
        FileConfiguration msg = plugin.getMessages();

        if (cat.equals("cb")) {
            if (!isConsole) {
                if (!(sender instanceof Player p)) return true;
                List<String> cbAllowed = plugin.getConfig().getStringList("cb-allowed-players");
                if (!plugin.getConfig().getStringList("allowed-players").contains(p.getName()) || !cbAllowed.contains(p.getName())) {
                    send(sender, msg.getString("no-permission-cb"));
                    return true;
                }
            }
        } else if (cat.equals("kickban")) {
            if (!isConsole) {
                if (!(sender instanceof Player p) || !plugin.getConfig().getStringList("kickban-players").contains(p.getName())) {
                    send(sender, msg.getString("no-permission-kickban"));
                    return true;
                }
            }
        } else if (cat.equals("speak")) {
            if (!isConsole) {
                if (!(sender instanceof Player p) || !plugin.getConfig().getStringList("speak-players").contains(p.getName())) {
                    send(sender, msg.getString("no-permission-speak"));
                    return true;
                }
            }
        } else if (cat.equals("kill")) {
            if (!isConsole) {
                if (!(sender instanceof Player p) || !plugin.getConfig().getStringList("allowed-players").contains(p.getName())) {
                    send(sender, msg.getString("no-permission-kill"));
                    return true;
                }
            }
        } else if (cat.equals("package") || cat.equals("protect") || cat.equals("allplayerlist")) {
            if (!isConsole) return noConsole(sender);
        } else {
            if (!isConsole) {
                if (!(sender instanceof Player p) || !plugin.getConfig().getStringList("allowed-players").contains(p.getName())) {
                    send(sender, msg.getString("no-permission-default"));
                    return true;
                }
            }
        }

        switch (cat) {
            case "speak":
                if (args.length < 2) {
                    send(sender, msg.getString("usage-speak"));
                    return true;
                }
                List<String> speakAllowed = plugin.getConfig().getStringList("speak-players");
                List<String> mutedPlayers = plugin.getConfig().getStringList("muted-players");

                if (act.equals("allow")) {
                    if (!isConsole) return noConsole(sender);
                    if (args.length < 3) {
                        send(sender, msg.getString("usage-speak-allow"));
                        return true;
                    }
                    String subAct = args[2].toLowerCase();
                    if (subAct.equals("list")) {
                        send(sender, msg.getString("list-speak-allowed").replace("{list}", joinList(speakAllowed)));
                    } else if (subAct.equals("add")) {
                        if (args.length < 4) return true;
                        List<String> targets = resolveTargets(sender, args[3]);
                        if (targets.isEmpty()) {
                            send(sender, msg.getString("player-not-found"));
                            return true;
                        }
                        for (String name : targets) {
                            if (!speakAllowed.contains(name)) {
                                speakAllowed.add(name);
                                send(sender, msg.getString("allow-add").replace("{target}", name));
                                log("log-mute-add", "{target}", name);
                            }
                        }
                        plugin.getConfig().set("speak-players", speakAllowed);
                        plugin.saveConfig();
                    } else if (subAct.equals("del")) {
                        if (args.length < 4) return true;
                        List<String> targets = resolveTargets(sender, args[3]);
                        for (String name : targets) {
                            if (speakAllowed.remove(name)) {
                                send(sender, msg.getString("allow-del").replace("{target}", name));
                                log("log-mute-del", "{target}", name);
                            }
                        }
                        plugin.getConfig().set("speak-players", speakAllowed);
                        plugin.saveConfig();
                    }
                } else if (act.equals("mute") || act.equals("unmute") || act.equals("toggle")) {
                    if (args.length < 3) return true;
                    List<String> targets = resolveTargets(sender, args[2]);
                    if (targets.isEmpty()) {
                        send(sender, msg.getString("selector-empty"));
                        return true;
                    }

                    for (String targetName : targets) {
                        boolean isMuted = mutedPlayers.contains(targetName);
                        boolean doMute = act.equals("mute") || (act.equals("toggle") && !isMuted);

                        if (doMute && !isMuted) {
                            mutedPlayers.add(targetName);
                            Bukkit.broadcast(prefixed(msg.getString("mute-border-top")));
                            Bukkit.broadcast(prefixedGradient(msg.getString("mute-text").replace("{target}", targetName), NamedTextColor.RED, NamedTextColor.GOLD));
                            Bukkit.broadcast(prefixed(msg.getString("mute-subtext")));
                            Bukkit.broadcast(prefixed(msg.getString("mute-border-bottom")));

                            Location loc = sender instanceof Player p ? p.getLocation() : new Location(Bukkit.getWorlds().get(0), 0, 0, 0);
                            logWarn("log-mute-set",
                                    "{sender}", sender.getName(),
                                    "{x}", String.format("%.1f", loc.getX()),
                                    "{y}", String.format("%.1f", loc.getY()),
                                    "{z}", String.format("%.1f", loc.getZ()),
                                    "{target}", targetName);
                        } else if (!doMute && isMuted) {
                            mutedPlayers.remove(targetName);
                            Bukkit.broadcast(prefixed(msg.getString("unmute-border-top")));
                            Bukkit.broadcast(prefixedGradient(msg.getString("unmute-text").replace("{target}", targetName), NamedTextColor.GREEN, NamedTextColor.AQUA));
                            Bukkit.broadcast(prefixed(msg.getString("unmute-subtext")));
                            Bukkit.broadcast(prefixed(msg.getString("unmute-border-bottom")));

                            Location loc = sender instanceof Player p ? p.getLocation() : new Location(Bukkit.getWorlds().get(0), 0, 0, 0);
                            logWarn("log-unmute-set",
                                    "{sender}", sender.getName(),
                                    "{x}", String.format("%.1f", loc.getX()),
                                    "{y}", String.format("%.1f", loc.getY()),
                                    "{z}", String.format("%.1f", loc.getZ()),
                                    "{target}", targetName);
                        } else {
                            send(sender, doMute ? msg.getString("already-muted").replace("{target}", targetName) : msg.getString("not-muted").replace("{target}", targetName));
                        }
                    }
                    plugin.getConfig().set("muted-players", mutedPlayers);
                    plugin.saveConfig();
                } else if (act.equals("list")) {
                    send(sender, msg.getString("list-muted").replace("{list}", joinList(mutedPlayers)));
                }
                return true;

            case "kill":
                if (args.length < 2) return true;
                List<String> killAllowed = plugin.getConfig().getStringList("allowed-players");
                if (act.equals("give")) {
                    List<String> targets = resolveTargets(sender, args.length >= 3 ? args[2] : (sender instanceof Player p ? p.getName() : ""));
                    if (targets.isEmpty()) {
                        send(sender, msg.getString("player-offline"));
                        return true;
                    }
                    for (String name : targets) {
                        Player target = Bukkit.getPlayerExact(name);
                        if (target != null) {
                            target.getInventory().addItem(KillUtil.createKillSword());
                            send(sender, msg.getString("give-kill").replace("{target}", target.getName()));
                            log("log-give-kill", "{target}", name);
                        }
                    }
                } else if (act.equals("allow")) {
                    if (!isConsole) return noConsole(sender);
                    if (args.length < 3) {
                        send(sender, msg.getString("usage-kill-allow"));
                        return true;
                    }
                    String subAct = args[2].toLowerCase();
                    if (subAct.equals("list")) {
                        send(sender, msg.getString("list-kill-allowed").replace("{list}", joinList(killAllowed)));
                    } else if (subAct.equals("add")) {
                        if (args.length < 4) return true;
                        List<String> targets = resolveTargets(sender, args[3]);
                        if (targets.isEmpty()) {
                            send(sender, msg.getString("player-not-found"));
                            return true;
                        }
                        for (String name : targets) {
                            if (!killAllowed.contains(name)) {
                                killAllowed.add(name);
                                send(sender, msg.getString("allow-add").replace("{target}", name));
                                log("log-kill-add", "{target}", name);
                            }
                        }
                        plugin.getConfig().set("allowed-players", killAllowed);
                        plugin.saveConfig();
                    } else if (subAct.equals("del")) {
                        if (args.length < 4) return true;
                        List<String> targets = resolveTargets(sender, args[3]);
                        for (String name : targets) {
                            if (killAllowed.remove(name)) {
                                send(sender, msg.getString("allow-del").replace("{target}", name));
                                log("log-kill-del", "{target}", name);
                            }
                        }
                        plugin.getConfig().set("allowed-players", killAllowed);
                        plugin.saveConfig();
                    }
                } else if (act.equals("global")) {
                    if (!isConsole) return noConsole(sender);
                    if (args.length < 3) return true;
                    String subAct = args[2].toLowerCase();
                    if (subAct.equals("on")) {
                        plugin.getConfig().set("global-enabled", true);
                        plugin.saveConfig();
                        send(sender, msg.getString("global-on"));
                    } else if (subAct.equals("off")) {
                        plugin.getConfig().set("global-enabled", false);
                        plugin.saveConfig();
                        send(sender, msg.getString("global-off"));
                    } else if (subAct.equals("allon")) {
                        plugin.getConfig().set("force-mode", 1);
                        plugin.saveConfig();
                        send(sender, msg.getString("force-allon"));
                    } else if (subAct.equals("alloff")) {
                        plugin.getConfig().set("force-mode", 2);
                        plugin.saveConfig();
                        send(sender, msg.getString("force-alloff"));
                    } else if (subAct.equals("true")) {
                        plugin.getConfig().set("force-mode", 0);
                        plugin.saveConfig();
                        send(sender, msg.getString("force-true"));
                    }
                } else if (act.equals("only")) {
                    if (!isConsole) return noConsole(sender);
                    if (args.length < 3) return true;
                    String subAct = args[2].toLowerCase();
                    List<String> onlyList = plugin.getConfig().getStringList("only-players");
                    if (subAct.equals("list")) {
                        send(sender, msg.getString("list-only").replace("{list}", joinList(onlyList)));
                    } else if (subAct.equals("on")) {
                        if (args.length < 4) return true;
                        List<String> targets = resolveTargets(sender, args[3]);
                        for (String name : targets) {
                            if (!onlyList.contains(name)) onlyList.add(name);
                            if (!killAllowed.contains(name)) killAllowed.add(name);
                            send(sender, msg.getString("only-on").replace("{target}", name));
                            log("log-only-on", "{target}", name);
                        }
                        plugin.getConfig().set("only-players", onlyList);
                        plugin.getConfig().set("allowed-players", killAllowed);
                        plugin.saveConfig();
                    } else if (subAct.equals("off")) {
                        if (args.length < 4) return true;
                        List<String> targets = resolveTargets(sender, args[3]);
                        for (String name : targets) {
                            if (onlyList.remove(name)) {
                                send(sender, msg.getString("only-off").replace("{target}", name));
                                log("log-only-off", "{target}", name);
                            }
                        }
                        plugin.getConfig().set("only-players", onlyList);
                        plugin.saveConfig();
                    }
                }
                return true;

            case "kickban":
                if (args.length < 2) return true;
                List<String> kbAllowed = plugin.getConfig().getStringList("kickban-players");
                if (act.equals("give")) {
                    List<String> targets = resolveTargets(sender, args.length >= 3 ? args[2] : (sender instanceof Player p ? p.getName() : ""));
                    if (targets.isEmpty()) {
                        send(sender, msg.getString("player-offline"));
                        return true;
                    }
                    for (String name : targets) {
                        Player target = Bukkit.getPlayerExact(name);
                        if (target != null) {
                            target.getInventory().addItem(KillUtil.createKickBanSword());
                            send(sender, msg.getString("give-kickban").replace("{target}", target.getName()));
                            log("log-give-kb", "{target}", name);
                        }
                    }
                } else if (act.equals("allow")) {
                    if (!isConsole) return noConsole(sender);
                    if (args.length < 3) {
                        send(sender, msg.getString("usage-kickban-allow"));
                        return true;
                    }
                    String subAct = args[2].toLowerCase();
                    if (subAct.equals("list")) {
                        send(sender, msg.getString("list-kickban-allowed").replace("{list}", joinList(kbAllowed)));
                    } else if (subAct.equals("add")) {
                        if (args.length < 4) return true;
                        List<String> targets = resolveTargets(sender, args[3]);
                        if (targets.isEmpty()) {
                            send(sender, msg.getString("player-not-found"));
                            return true;
                        }
                        for (String name : targets) {
                            if (!kbAllowed.contains(name)) {
                                kbAllowed.add(name);
                                send(sender, msg.getString("allow-add").replace("{target}", name));
                                log("log-kb-add", "{target}", name);
                            }
                        }
                        plugin.getConfig().set("kickban-players", kbAllowed);
                        plugin.saveConfig();
                    } else if (subAct.equals("del")) {
                        if (args.length < 4) return true;
                        List<String> targets = resolveTargets(sender, args[3]);
                        for (String name : targets) {
                            if (kbAllowed.remove(name)) {
                                send(sender, msg.getString("allow-del").replace("{target}", name));
                                log("log-kb-del", "{target}", name);
                            }
                        }
                        plugin.getConfig().set("kickban-players", kbAllowed);
                        plugin.saveConfig();
                    }
                }
                return true;

            case "server":
                if (!isConsole) return noConsole(sender);
                if (args.length < 2) return true;
                if (act.equals("stop")) plugin.pauseServer(sender);
                else if (act.equals("start")) plugin.resumeServer();
                return true;

            case "repair":
                if (!isConsole) return noConsole(sender);
                if (args.length < 2) return true;
                if (act.equals("list")) {
                    List<String> hList = plugin.getConfig().getStringList("repair-players");
                    send(sender, msg.getString("list-repair").replace("{list}", joinList(hList)));
                } else if (act.equals("on") && args.length >= 3) {
                    List<String> targets = resolveTargets(sender, args[2]);
                    List<String> repairList = plugin.getConfig().getStringList("repair-players");
                    for (String name : targets) {
                        if (!repairList.contains(name)) repairList.add(name);
                        Player honTarget = Bukkit.getPlayerExact(name);
                        if (honTarget != null) {
                            honTarget.clearTitle();
                            honTarget.showTitle(Title.title(TextUtil.parse(msg.getString("repair-on-title")), Component.empty(), Title.Times.times(Duration.ZERO, Duration.ofSeconds(3), Duration.ofSeconds(1))));
                            broadcast(msg.getString("repair-on").replace("{target}", name));
                            log("log-repair-on", "{target}", name);
                        }
                    }
                    plugin.getConfig().set("repair-players", repairList);
                    plugin.saveConfig();
                } else if (act.equals("off") && args.length >= 3) {
                    List<String> targets = resolveTargets(sender, args[2]);
                    List<String> repairOffList = plugin.getConfig().getStringList("repair-players");
                    for (String name : targets) {
                        repairOffList.remove(name);
                        Player hoffTarget = Bukkit.getPlayerExact(name);
                        if (hoffTarget != null) {
                            hoffTarget.clearTitle();
                            hoffTarget.showTitle(Title.title(TextUtil.parse(msg.getString("repair-off-title")), Component.empty(), Title.Times.times(Duration.ZERO, Duration.ofSeconds(3), Duration.ofSeconds(1))));
                            broadcast(msg.getString("repair-off").replace("{target}", name));
                            log("log-repair-off", "{target}", name);
                        }
                    }
                    plugin.getConfig().set("repair-players", repairOffList);
                    plugin.saveConfig();
                }
                return true;

            case "cb":
                if (args.length < 2) return true;
                if (act.equals("list")) {
                    send(sender, msg.getString("cb-header"));
                    int cbsCount = 0;
                    for (World world : Bukkit.getWorlds()) {
                        Component envComp = switch (world.getEnvironment()) {
                            case NORMAL -> Component.text(msg.getString("cb-env-normal")).color(NamedTextColor.GREEN);
                            case NETHER -> Component.text(msg.getString("cb-env-nether")).color(NamedTextColor.RED);
                            case THE_END -> Component.text(msg.getString("cb-env-end")).color(NamedTextColor.YELLOW);
                            default -> Component.text(world.getName()).color(NamedTextColor.WHITE);
                        };
                        for (Chunk chunk : world.getLoadedChunks()) {
                            for (BlockState state : chunk.getTileEntities()) {
                                if (state instanceof org.bukkit.block.CommandBlock cmd) {
                                    if (cbsCount > 0) sender.sendMessage(Component.empty());
                                    Component typeComp = switch (cmd.getBlock().getType()) {
                                        case REPEATING_COMMAND_BLOCK -> Component.text(msg.getString("cb-type-repeat")).color(NamedTextColor.LIGHT_PURPLE);
                                        case CHAIN_COMMAND_BLOCK -> Component.text(msg.getString("cb-type-chain")).color(NamedTextColor.DARK_AQUA);
                                        default -> Component.text(msg.getString("cb-type-pulse")).color(NamedTextColor.GOLD);
                                    };

                                    boolean conditional = false;
                                    org.bukkit.block.data.BlockData blockData = cmd.getBlockData();
                                    if (blockData instanceof org.bukkit.block.data.type.CommandBlock cbData) conditional = cbData.isConditional();
                                    Component condComp = conditional ? Component.text(msg.getString("cb-cond-true")).color(NamedTextColor.GREEN) : Component.text(msg.getString("cb-cond-false")).color(NamedTextColor.BLUE);

                                    boolean auto = false;
                                    try {
                                        Object tileEntity = cmd.getClass().getMethod("getTileEntity").invoke(cmd);
                                        auto = (boolean) tileEntity.getClass().getMethod("isAutomatic").invoke(tileEntity);
                                    } catch (Exception ignored) {}
                                    Component modeComp = auto ? Component.text(msg.getString("cb-mode-auto")).color(NamedTextColor.YELLOW) : Component.text(msg.getString("cb-mode-redstone")).color(NamedTextColor.RED);

                                    Component stateComp = auto ? Component.text(msg.getString("cb-state-auto")).color(NamedTextColor.GREEN) :
                                            (cmd.getBlock().isBlockPowered() || cmd.getBlock().isBlockIndirectlyPowered()
                                                    ? Component.text(msg.getString("cb-state-running")).color(NamedTextColor.RED)
                                                    : Component.text(msg.getString("cb-state-waiting")).color(NamedTextColor.WHITE));

                                    Location loc = cmd.getLocation();
                                    Component posComp = Component.text(String.format("（ %d , %d , %d ）", loc.getBlockX(), loc.getBlockY(), loc.getBlockZ())).color(NamedTextColor.WHITE);

                                    String cmdStr = cmd.getCommand();
                                    if (cmdStr == null || cmdStr.trim().isEmpty()) cmdStr = msg.getString("cb-list-none");
                                    Component cmdComp = Component.text(cmdStr).color(NamedTextColor.YELLOW);

                                    String lastOutputStr = msg.getString("cb-list-none");
                                    try {
                                        Component lastOutputComponent = cmd.lastOutput();
                                        if (lastOutputComponent != null) {
                                            lastOutputStr = PlainTextComponentSerializer.plainText().serialize(lastOutputComponent);
                                        }
                                    } catch (Exception e) {
                                        lastOutputStr = msg.getString("cb-list-cant-get");
                                    }
                                    if (lastOutputStr.isEmpty()) lastOutputStr = msg.getString("cb-list-none");
                                    else if (lastOutputStr.length() > 30) lastOutputStr = lastOutputStr.substring(0, 30) + "...";
                                    Component outputComp = Component.text(lastOutputStr).color(NamedTextColor.GRAY);

                                    String clickCmd = "/thekill cb remove " + world.getName() + " " + loc.getBlockX() + " " + loc.getBlockY() + " " + loc.getBlockZ();
                                    Component clickComp = Component.text(msg.getString("cb-click-clear")).color(NamedTextColor.RED)
                                            .clickEvent(ClickEvent.runCommand(clickCmd))
                                            .hoverEvent(HoverEvent.showText(Component.text(msg.getString("cb-click-clear-hover")).color(NamedTextColor.RED)));

                                    String fmt = msg.getString("cb-list-format");
                                    String[] parts = fmt.split("\\{type\\}|\\{env\\}|\\{pos\\}|\\{mode\\}|\\{cond\\}|\\{state\\}|\\{cmd\\}|\\{output\\}|\\{click\\}", -1);

                                    Component result = TextUtil.parse(parts.length > 0 ? parts[0] : "");
                                    if (parts.length > 1) result = result.append(typeComp).append(TextUtil.parse(parts[1]));
                                    if (parts.length > 2) result = result.append(envComp).append(TextUtil.parse(parts[2]));
                                    if (parts.length > 3) result = result.append(posComp).append(TextUtil.parse(parts[3]));
                                    if (parts.length > 4) result = result.append(modeComp).append(TextUtil.parse(parts[4]));
                                    if (parts.length > 5) result = result.append(condComp).append(TextUtil.parse(parts[5]));
                                    if (parts.length > 6) result = result.append(stateComp).append(TextUtil.parse(parts[6]));
                                    if (parts.length > 7) result = result.append(cmdComp).append(TextUtil.parse(parts[7]));
                                    if (parts.length > 8) result = result.append(outputComp).append(TextUtil.parse(parts[8]));
                                    if (parts.length > 9) result = result.append(clickComp).append(TextUtil.parse(parts[9]));

                                    sender.sendMessage(result);
                                    cbsCount++;
                                }
                            }
                        }
                    }
                    if (cbsCount == 0) send(sender, msg.getString("cb-none-loaded"));
                    else {
                        sender.sendMessage(Component.empty());
                        send(sender, msg.getString("cb-total").replace("{count}", String.valueOf(cbsCount)));
                    }
                } else if (act.equals("air")) {
                    if (!isConsole) return noConsole(sender);
                    int removedCount = 0;
                    for (World world : Bukkit.getWorlds()) {
                        for (Chunk chunk : world.getLoadedChunks()) {
                            for (BlockState state : chunk.getTileEntities()) {
                                if (state instanceof org.bukkit.block.CommandBlock) {
                                    state.getBlock().setType(Material.AIR);
                                    removedCount++;
                                }
                            }
                        }
                    }
                    send(sender, msg.getString("cb-air-success").replace("{count}", String.valueOf(removedCount)));
                } else if (act.equals("remove") && args.length >= 6) {
                    World world = Bukkit.getWorld(args[2]);
                    if (world == null) {
                        send(sender, msg.getString("world-not-exist"));
                        return true;
                    }
                    try {
                        int x = Integer.parseInt(args[3]), y = Integer.parseInt(args[4]), z = Integer.parseInt(args[5]);
                        org.bukkit.block.Block block = world.getBlockAt(x, y, z);
                        if (block.getState() instanceof org.bukkit.block.CommandBlock) {
                            block.setType(Material.AIR);
                            send(sender, msg.getString("clear-cb-success"));
                        } else {
                            send(sender, msg.getString("not-commandblock"));
                        }
                    } catch (NumberFormatException e) {
                        send(sender, msg.getString("invalid-coords"));
                    }
                } else if (act.equals("allow")) {
                    if (!isConsole) return noConsole(sender);
                    if (args.length < 3) {
                        send(sender, msg.getString("usage-cb-allow"));
                        return true;
                    }
                    String allowAct = args[2].toLowerCase();
                    List<String> cbAllowed = plugin.getConfig().getStringList("cb-allowed-players");
                    if (allowAct.equals("list")) {
                        send(sender, msg.getString("list-cb-allowed").replace("{list}", joinList(cbAllowed)));
                    } else if (allowAct.equals("add")) {
                        if (args.length < 4) return true;
                        List<String> targets = resolveTargets(sender, args[3]);
                        for (String name : targets) {
                            if (!cbAllowed.contains(name)) {
                                cbAllowed.add(name);
                                send(sender, msg.getString("allow-add").replace("{target}", name));
                                log("log-cb-add", "{target}", name);
                            }
                        }
                        plugin.getConfig().set("cb-allowed-players", cbAllowed);
                        plugin.saveConfig();
                    } else if (allowAct.equals("del")) {
                        if (args.length < 4) return true;
                        List<String> targets = resolveTargets(sender, args[3]);
                        for (String name : targets) {
                            if (cbAllowed.remove(name)) {
                                send(sender, msg.getString("allow-del").replace("{target}", name));
                                log("log-cb-del", "{target}", name);
                            }
                        }
                        plugin.getConfig().set("cb-allowed-players", cbAllowed);
                        plugin.saveConfig();
                    }
                }
                return true;

            case "see":
                if (args.length < 2) return true;
                if (act.equals("list")) {
                    List<String> seeList = plugin.getConfig().getStringList("see-all-players");
                    send(sender, msg.getString("list-glow").replace("{list}", joinList(seeList)));
                } else if (act.equals("on")) {
                    List<String> targets = resolveTargets(sender, args.length >= 3 ? args[2] : (sender instanceof Player p ? p.getName() : ""));
                    if (targets.isEmpty()) {
                        send(sender, msg.getString("player-offline"));
                        return true;
                    }
                    List<String> sList = plugin.getConfig().getStringList("see-all-players");
                    for (String name : targets) {
                        if (!sList.contains(name)) sList.add(name);
                        Player seeTarget = Bukkit.getPlayerExact(name);
                        if (seeTarget != null) {
                            plugin.updatePlayerGlow(seeTarget);
                            plugin.logGlowToggle(seeTarget, true);
                            send(sender, msg.getString("glow-on").replace("{target}", name));
                        }
                    }
                    plugin.getConfig().set("see-all-players", sList);
                    plugin.saveConfig();
                } else if (act.equals("off")) {
                    List<String> targets = resolveTargets(sender, args.length >= 3 ? args[2] : (sender instanceof Player p ? p.getName() : ""));
                    if (targets.isEmpty()) {
                        send(sender, msg.getString("player-offline"));
                        return true;
                    }
                    List<String> sOffList = plugin.getConfig().getStringList("see-all-players");
                    for (String name : targets) {
                        if (plugin.getConfig().getStringList("ht-see-all-players").contains(name)) {
                            send(sender, msg.getString("forced-glow-on").replace("{target}", name));
                            continue;
                        }
                        if (sOffList.remove(name)) {
                            Player seeOffTarget = Bukkit.getPlayerExact(name);
                            if (seeOffTarget != null) {
                                plugin.clearPlayerGlow(seeOffTarget);
                                plugin.logGlowToggle(seeOffTarget, false);
                            }
                            send(sender, msg.getString("glow-off").replace("{target}", name));
                        } else {
                            send(sender, msg.getString("not-glowing").replace("{target}", name));
                        }
                    }
                    plugin.getConfig().set("see-all-players", sOffList);
                    plugin.saveConfig();
                } else if (act.equals("forceon")) {
                    if (!isConsole) return noConsole(sender);
                    if (args.length < 3) return true;
                    List<String> targets = resolveTargets(sender, args[2]);
                    List<String> htList = plugin.getConfig().getStringList("ht-see-all-players");
                    for (String name : targets) {
                        if (!htList.contains(name)) htList.add(name);
                        Player htTarget = Bukkit.getPlayerExact(name);
                        if (htTarget != null) {
                            plugin.updatePlayerGlow(htTarget);
                            send(sender, msg.getString("glow-on").replace("{target}", name));
                            log("log-glow-force-on", "{target}", name);
                        }
                    }
                    plugin.getConfig().set("ht-see-all-players", htList);
                    plugin.saveConfig();
                } else if (act.equals("forceoff")) {
                    if (!isConsole) return noConsole(sender);
                    if (args.length < 3) return true;
                    List<String> targets = resolveTargets(sender, args[2]);
                    List<String> htOffList = plugin.getConfig().getStringList("ht-see-all-players");
                    for (String name : targets) {
                        if (htOffList.remove(name)) {
                            Player htOffTarget = Bukkit.getPlayerExact(name);
                            if (htOffTarget != null && !plugin.getConfig().getStringList("see-all-players").contains(name)) {
                                plugin.clearPlayerGlow(htOffTarget);
                            }
                            send(sender, msg.getString("glow-off").replace("{target}", name));
                            log("log-glow-force-off", "{target}", name);
                        } else {
                            send(sender, msg.getString("not-in-forced-glow").replace("{target}", name));
                        }
                    }
                    plugin.getConfig().set("ht-see-all-players", htOffList);
                    plugin.saveConfig();
                } else if (act.equals("forcelist")) {
                    if (!isConsole) return noConsole(sender);
                    List<String> htListShow = plugin.getConfig().getStringList("ht-see-all-players");
                    send(sender, msg.getString("list-forced-glow").replace("{list}", joinList(htListShow)));
                }
                return true;

            case "package":
                handlePackage(sender, args);
                return true;

            case "protect":
                handleProtect(sender, args);
                return true;

            case "allplayerlist":
                handleAllPlayerList(sender, args);
                return true;

            case "reload":
                if (!isConsole) return noConsole(sender);
                plugin.reloadConfig();
                plugin.loadMessages();
                send(sender, msg.getString("config-reloaded"));
                return true;

            case "unload":
                if (!isConsole) return noConsole(sender);
                send(sender, msg.getString("unloading"));
                Bukkit.getScheduler().runTask(TheKillPlugin.getInstance(), () -> Bukkit.getPluginManager().disablePlugin(TheKillPlugin.getInstance()));
                return true;

            case "help":
                sendHelp(sender);
                return true;

            default:
                send(sender, msg.getString("unknown-command"));
                return true;
        }
    }

    private void handleAllPlayerList(CommandSender sender, String[] args) {
        FileConfiguration msg = plugin.getMessages();
        PlayerDataManager pdm = plugin.getPlayerDataManager();
        List<OfflinePlayer> targets;
        if (args.length >= 2) {
            targets = resolveOfflinePlayers(sender, args[1]);
            if (targets.isEmpty()) {
                sender.sendMessage(TextUtil.parse(msg.getString("allplayerlist-player-not-found")));
                return;
            }
        } else {
            targets = new ArrayList<>(Arrays.asList(Bukkit.getOfflinePlayers()));
        }
        String headerFmt = msg.getString("allplayerlist-header");
        String line1Fmt = msg.getString("allplayerlist-line1");
        String line2Fmt = msg.getString("allplayerlist-line2");
        String line3Fmt = msg.getString("allplayerlist-line3");
        String packNone = msg.getString("allplayerlist-pack-none");
        String packFmt = msg.getString("allplayerlist-pack");
        String unknownPlayer = msg.getString("unknown-player");
        String unknownIp = msg.getString("unknown-ip");
        String unknownTime = msg.getString("unknown-time");

        for (OfflinePlayer op : targets) {
            UUID uuid = op.getUniqueId();
            String name = op.getName() != null ? op.getName() : pdm.getName(uuid);
            if (name == null) name = unknownPlayer;
            String ip = pdm.getLastIp(uuid);
            if (ip == null) ip = unknownIp;

            sender.sendMessage(TextUtil.parse(headerFmt.replace("{name}", name)));
            sender.sendMessage(TextUtil.parse(line1Fmt.replace("{uuid}", uuid.toString()).replace("{ip}", ip)));

            long lastLogin = pdm.getLastLogin(uuid);
            String lastLoginStr = lastLogin > 0 ? formatTime(lastLogin) : unknownTime;
            sender.sendMessage(TextUtil.parse(line2Fmt
                    .replace("{alltime}", formatDuration(pdm.getTotalPlaytime(uuid)))
                    .replace("{jointime}", lastLoginStr)
                    .replace("{time}", formatDuration(pdm.getLastSessionPlaytime(uuid)))));

            sender.sendMessage(TextUtil.parse(line3Fmt));
            List<String> packs = getEffectivePacks(uuid);
            if (packs.isEmpty()) {
                sender.sendMessage(TextUtil.parse(packNone));
            } else {
                for (String p : packs) {
                    sender.sendMessage(TextUtil.parse(packFmt.replace("{pack}", p)));
                }
            }
        }
    }

    private List<OfflinePlayer> resolveOfflinePlayers(CommandSender sender, String arg) {
        List<OfflinePlayer> list = new ArrayList<>();
        if (arg == null || arg.isEmpty()) return list;
        Player online = Bukkit.getPlayerExact(arg);
        if (online != null) {
            list.add(online);
            return list;
        }
        if (arg.startsWith("@")) {
            try {
                List<Entity> entities = Bukkit.selectEntities(sender, arg);
                for (Entity e : entities) {
                    if (e instanceof Player p) list.add(p);
                }
            } catch (Exception ignored) {}
            return list;
        }
        OfflinePlayer op = Bukkit.getOfflinePlayer(arg);
        if (op != null && (op.hasPlayedBefore() || op.isOnline())) list.add(op);
        return list;
    }

    private List<String> getEffectivePacks(UUID uuid) {
        List<String> result = new ArrayList<>();
        FileConfiguration msg = plugin.getMessages();
        String fmt = msg.getString("allplayerlist-pack-format");
        ConfigurationSection root = plugin.getConfig().getConfigurationSection("package-push");
        if (root == null) return result;
        String uuidStr = uuid.toString();
        for (String packName : root.getKeys(false)) {
            ConfigurationSection pkg = root.getConfigurationSection(packName);
            if (pkg == null) continue;
            String globalMode = pkg.getString("global.mode", "none");
            if (!globalMode.equals("none")) {
                result.add(fmt.replace("{pack}", packName).replace("{mode}", modeLabel(globalMode)));
                continue;
            }
            ConfigurationSection players = pkg.getConfigurationSection("players");
            if (players != null) {
                String pMode = players.getString(uuidStr + ".mode", "none");
                if (!pMode.equals("none")) {
                    result.add(fmt.replace("{pack}", packName).replace("{mode}", modeLabel(pMode)));
                }
            }
        }
        return result;
    }

    private void handleProtect(CommandSender sender, String[] args) {
        FileConfiguration msg = plugin.getMessages();
        if (args.length < 2) {
            send(sender, msg.getString("protect-usage"));
            return;
        }
        List<String> protectedList = plugin.getConfig().getStringList("protected-players");
        String sub = args[1].toLowerCase();
        if (sub.equals("list")) {
            send(sender, msg.getString("protect-list")
                    .replace("{list}", protectedList.isEmpty() ? msg.getString("protect-list-empty") : String.join(msg.getString("list-separator"), protectedList)));
        } else if (sub.equals("add")) {
            if (args.length < 3) {
                send(sender, msg.getString("protect-usage-add"));
                return;
            }
            List<String> targets = resolveTargets(sender, args[2]);
            if (targets.isEmpty()) {
                send(sender, msg.getString("protect-player-not-found"));
                return;
            }
            for (String name : targets) {
                if (!protectedList.contains(name)) {
                    protectedList.add(name);
                    send(sender, msg.getString("protect-add").replace("{target}", name));
                    log("log-protect-add", "{target}", name);
                }
            }
            plugin.getConfig().set("protected-players", protectedList);
            plugin.saveConfig();
        } else if (sub.equals("del")) {
            if (args.length < 3) {
                send(sender, msg.getString("protect-usage-del"));
                return;
            }
            List<String> targets = resolveTargets(sender, args[2]);
            if (targets.isEmpty()) {
                send(sender, msg.getString("protect-player-not-found"));
                return;
            }
            for (String name : targets) {
                if (protectedList.remove(name)) {
                    send(sender, msg.getString("protect-del").replace("{target}", name));
                    log("log-protect-del", "{target}", name);
                }
            }
            plugin.getConfig().set("protected-players", protectedList);
            plugin.saveConfig();
        }
    }

    private void handlePackage(CommandSender sender, String[] args) {
        FileConfiguration msg = plugin.getMessages();
        if (args.length < 2) {
            send(sender, msg.getString("package-usage"));
            send(sender, msg.getString("package-usage-list"));
            return;
        }
        if (args[1].equalsIgnoreCase("list")) {
            listPackages(sender);
            return;
        }
        if (args.length < 4) {
            send(sender, msg.getString("package-usage"));
            return;
        }

        PackageManager pm = plugin.getPackageManager();
        if (!pm.isHttpEnabled()) {
            send(sender, msg.getString("package-http-disabled"));
            return;
        }

        String targetArg = args[1];
        String mode = args[2].toLowerCase();
        String fileName = args[3];
        boolean must = false;
        for (int i = 4; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("--must")) must = true;
        }

        if (!mode.equals("join") && !mode.equals("now") && !mode.equals("nextjoin")) {
            send(sender, msg.getString("package-invalid-mode"));
            return;
        }

        File file = new File(pm.getPackagesDir(), fileName);
        if (!file.exists() || !file.isFile()) {
            send(sender, msg.getString("package-file-not-found").replace("{file}", fileName));
            return;
        }

        boolean global = targetArg.equalsIgnoreCase("@a") || targetArg.equalsIgnoreCase("all");
        List<Player> targets = new ArrayList<>();
        if (!global) {
            try {
                List<Entity> entities = Bukkit.selectEntities(sender, targetArg);
                for (Entity e : entities) {
                    if (e instanceof Player p) targets.add(p);
                }
            } catch (Exception ignored) {}
            if (targets.isEmpty() && !targetArg.startsWith("@")) {
                Player p = Bukkit.getPlayerExact(targetArg);
                if (p != null) targets.add(p);
            }
            if (targets.isEmpty()) {
                send(sender, msg.getString("package-target-not-found"));
                return;
            }
        }

        pm.pushPackage(global, targets, fileName, mode, must);
        String mustSuffix = must ? msg.getString("package-must-suffix") : "";
        if (global) {
            send(sender, msg.getString("package-pushed-global")
                    .replace("{file}", fileName)
                    .replace("{mode}", modeLabel(mode))
                    .replace("{must}", mustSuffix));
        } else {
            send(sender, msg.getString("package-pushed-target")
                    .replace("{count}", String.valueOf(targets.size()))
                    .replace("{file}", fileName)
                    .replace("{mode}", modeLabel(mode))
                    .replace("{must}", mustSuffix));
        }
    }

    private void listPackages(CommandSender sender) {
        FileConfiguration msg = plugin.getMessages();
        PackageManager pm = plugin.getPackageManager();
        File packagesDir = pm.getPackagesDir();
        if (!packagesDir.exists() || !packagesDir.isDirectory()) {
            send(sender, msg.getString("package-list-dir-not-exist"));
            return;
        }
        File[] files = packagesDir.listFiles();
        if (files == null || files.length == 0) {
            send(sender, msg.getString("package-list-empty"));
            return;
        }

        ConfigurationSection root = plugin.getConfig().getConfigurationSection("package-push");
        send(sender, msg.getString("package-list-header"));
        int count = 0;
        for (File f : files) {
            if (!f.isFile()) continue;
            String name = f.getName();
            ConfigurationSection pkgSection = root != null ? root.getConfigurationSection(name) : null;

            String desc = pkgSection != null ? pkgSection.getString("desc", "") : "";
            if (desc.isEmpty()) desc = msg.getString("package-list-desc-none");
            String globalMode = pkgSection != null ? pkgSection.getString("global.mode", "none") : "none";
            long globalTime = pkgSection != null ? pkgSection.getLong("global.time", 0) : 0;

            String globalStatus;
            switch (globalMode) {
                case "now":
                    if (globalTime > 0) {
                        globalStatus = msg.getString("package-list-global-now-time").replace("{time}", formatTime(globalTime));
                    } else {
                        globalStatus = msg.getString("package-list-global-now");
                    }
                    break;
                case "join":
                    globalStatus = msg.getString("package-list-global-join");
                    break;
                case "nextjoin":
                    globalStatus = msg.getString("package-list-global-nextjoin");
                    break;
                default:
                    globalStatus = msg.getString("package-list-global-none");
                    break;
            }

            StringBuilder playersStr = new StringBuilder();
            if (pkgSection != null) {
                ConfigurationSection playersSection = pkgSection.getConfigurationSection("players");
                if (playersSection != null) {
                    String sep = msg.getString("package-list-players-sep");
                    String pFmt = msg.getString("package-list-players-format");
                    for (String uuidStr : playersSection.getKeys(false)) {
                        String pMode = playersSection.getString(uuidStr + ".mode", "none");
                        if (pMode.equals("none")) continue;
                        String playerName = msg.getString("package-list-player-unknown");
                        try {
                            OfflinePlayer op = Bukkit.getOfflinePlayer(UUID.fromString(uuidStr));
                            if (op.getName() != null) playerName = op.getName();
                        } catch (Exception ignored) {}
                        if (playersStr.length() > 0) playersStr.append(sep);
                        playersStr.append(pFmt.replace("{player}", playerName).replace("{mode}", modeLabel(pMode)));
                    }
                }
            }
            String playersFinal = playersStr.length() > 0 ? playersStr.toString() : msg.getString("package-list-players-none");

            send(sender, msg.getString("package-list-format")
                    .replace("{name}", name)
                    .replace("{desc}", desc)
                    .replace("{status}", globalStatus)
                    .replace("{players}", playersFinal));
            count++;
        }
        if (count == 0) {
            send(sender, msg.getString("package-list-empty"));
        }
    }

    private String formatTime(long ms) {
        return new SimpleDateFormat(plugin.getMessages().getString("time-format", "yyyy-MM-dd HH:mm")).format(new Date(ms));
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

    private String modeLabel(String mode) {
        FileConfiguration msg = plugin.getMessages();
        switch (mode) {
            case "now": return msg.getString("package-list-mode-now");
            case "join": return msg.getString("package-list-mode-join");
            case "nextjoin": return msg.getString("package-list-mode-nextjoin");
            default: return mode;
        }
    }

    private Component prefixedGradient(String text, NamedTextColor c1, NamedTextColor c2) {
        return TextUtil.parse(plugin.getMessages().getString("server-prefix", ""))
                .append(TextUtil.gradient(text, c1, c2, true));
    }

    private boolean noConsole(CommandSender sender) {
        send(sender, plugin.getMessages().getString("no-console"));
        return true;
    }

    private List<String> resolveTargets(CommandSender sender, String targetArg) {
        List<String> names = new ArrayList<>();
        if (targetArg == null || targetArg.isEmpty()) return names;

        Player exact = Bukkit.getPlayerExact(targetArg);
        if (exact != null) {
            names.add(exact.getName());
            return names;
        }

        if (targetArg.startsWith("@")) {
            if (targetArg.equalsIgnoreCase("@a")) {
                for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                return names;
            }
            try {
                List<Entity> entities = Bukkit.selectEntities(sender, targetArg);
                for (Entity e : entities) {
                    if (e instanceof Player p) names.add(p.getName());
                }
            } catch (Exception ignored) {}
            return names;
        }

        names.add(targetArg);
        return names;
    }

    private void sendHelp(CommandSender sender) {
        boolean isConsole = sender instanceof ConsoleCommandSender;
        FileConfiguration msg = plugin.getMessages();

        send(sender, msg.getString("help-header"));
        for (String s : msg.getStringList("help-kill")) send(sender, s);
        for (String s : msg.getStringList("help-kickban")) {
            if (!isConsole && s.toLowerCase().contains("allow")) continue;
            send(sender, s);
        }
        for (String s : msg.getStringList("help-speak")) {
            if (!isConsole && s.toLowerCase().contains("allow")) continue;
            send(sender, s);
        }
        for (String s : msg.getStringList("help-other")) send(sender, s);
        if (isConsole) {
            for (String s : msg.getStringList("help-console")) send(sender, s);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> subs = new ArrayList<>();
            if (sender instanceof ConsoleCommandSender) {
                subs = Arrays.asList("kill", "kickban", "speak", "server", "repair", "cb", "see", "protect", "allplayerlist", "reload", "unload", "help", "package");
            } else {
                subs = Arrays.asList("kill", "kickban", "speak", "see", "help");
            }
            return fastComplete(args[0], subs.toArray(new String[0]));
        }

        String cat = args[0].toLowerCase();
        if (cat.equals("package")) {
            return completePackage(args);
        }
        if (cat.equals("protect")) {
            if (args.length == 2) return fastComplete(args[1], "list", "add", "del");
            if (args.length == 3 && (args[1].equalsIgnoreCase("add") || args[1].equalsIgnoreCase("del"))) {
                return getPlayerCompletions(args[2]);
            }
            return new ArrayList<>();
        }
        if (cat.equals("allplayerlist")) {
            if (args.length == 2) return getPlayerCompletions(args[1]);
            return new ArrayList<>();
        }
        String act = args.length > 1 ? args[1].toLowerCase() : "";

        if (args.length == 2) {
            List<String> acts = new ArrayList<>();
            if (cat.equals("kill")) acts = Arrays.asList("give", "allow", "only", "global");
            else if (cat.equals("kickban")) acts = Arrays.asList("give", "allow");
            else if (cat.equals("speak")) acts = Arrays.asList("allow", "mute", "unmute", "toggle", "list");
            else if (cat.equals("server")) acts = Arrays.asList("stop", "start");
            else if (cat.equals("repair")) acts = Arrays.asList("on", "off", "list");
            else if (cat.equals("cb")) acts = Arrays.asList("list", "air", "remove", "allow");
            else if (cat.equals("see")) acts = Arrays.asList("on", "off", "list", "forceon", "forceoff", "forcelist");
            if (!acts.isEmpty()) return fastComplete(args[1], acts.toArray(new String[0]));
        }

        if (args.length == 3) {
            if ((cat.equals("kill") || cat.equals("kickban") || cat.equals("speak")) && act.equals("give")) return getPlayerCompletions(args[2]);
            if (cat.equals("speak") && (act.equals("mute") || act.equals("unmute") || act.equals("toggle"))) return getPlayerCompletions(args[2]);
            if (cat.equals("repair") && (act.equals("on") || act.equals("off"))) return getPlayerCompletions(args[2]);
            if (cat.equals("see") && Arrays.asList("on", "off", "forceon", "forceoff").contains(act)) return getPlayerCompletions(args[2]);
            if (cat.equals("kill") && act.equals("allow")) return fastComplete(args[2], "add", "del", "list");
            if (cat.equals("kill") && act.equals("only")) return fastComplete(args[2], "on", "off", "list");
            if (cat.equals("kill") && act.equals("global")) return fastComplete(args[2], "on", "off", "allon", "alloff", "true");
            if (cat.equals("kickban") && act.equals("allow")) return fastComplete(args[2], "add", "del", "list");
            if (cat.equals("speak") && act.equals("allow")) return fastComplete(args[2], "add", "del", "list");
            if (cat.equals("cb") && act.equals("allow")) return fastComplete(args[2], "add", "del", "list");
        }

        if (args.length == 4) {
            String subAct = args[2].toLowerCase();
            if ((cat.equals("kill") || cat.equals("kickban") || cat.equals("speak") || cat.equals("cb"))
                    && act.equals("allow")
                    && (subAct.equals("add") || subAct.equals("del"))) {
                return getPlayerCompletions(args[3]);
            }
            if (cat.equals("kill") && act.equals("only") && (subAct.equals("on") || subAct.equals("off"))) {
                return getPlayerCompletions(args[3]);
            }
        }
        return new ArrayList<>();
    }

    private List<String> completePackage(String[] args) {
        if (args.length == 2) {
            List<String> opts = new ArrayList<>(Arrays.asList("list", "@a", "all", "@p", "@r", "@s"));
            for (Player p : Bukkit.getOnlinePlayers()) opts.add(p.getName());
            return fastComplete(args[1], opts.toArray(new String[0]));
        }
        if (args[1].equalsIgnoreCase("list")) return new ArrayList<>();
        if (args.length == 3) {
            return fastComplete(args[2], "join", "now", "nextjoin");
        }
        if (args.length == 4) {
            PackageManager pm = plugin.getPackageManager();
            List<String> files = new ArrayList<>();
            if (pm != null && pm.getPackagesDir() != null) {
                File[] fileArr = pm.getPackagesDir().listFiles();
                if (fileArr != null) {
                    for (File f : fileArr) {
                        if (f.isFile()) files.add(f.getName());
                    }
                }
            }
            return fastComplete(args[3], files.toArray(new String[0]));
        }
        if (args.length == 5) {
            return fastComplete(args[4], "--must");
        }
        return new ArrayList<>();
    }

    private List<String> getPlayerCompletions(String arg) {
        List<String> completions = new ArrayList<>(Arrays.asList("@a", "@p", "@r", "@s"));
        for (Player p : Bukkit.getOnlinePlayers()) completions.add(p.getName());
        List<String> result = new ArrayList<>();
        StringUtil.copyPartialMatches(arg, completions, result);
        return result;
    }

    private List<String> fastComplete(String arg, String... options) {
        List<String> completions = new ArrayList<>();
        StringUtil.copyPartialMatches(arg, Arrays.asList(options), completions);
        return completions;
    }
}