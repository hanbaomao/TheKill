package com.thekill;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class TheKillPlugin extends JavaPlugin {
    private static TheKillPlugin instance;
    private boolean serverPaused = false;
    private BukkitTask glowTask;
    private BukkitTask pauseTitleTask;
    private FileConfiguration messages;
    private VanillaCommandOverride vanillaOverride;
    private PackageManager packageManager;
    private PlayerDataManager playerDataManager;
    private KillGui killGui;
    private final Map<UUID, Set<UUID>> playerGlowingEntities = new HashMap<>();

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        saveResource("messages.yml", false);
        loadMessages();

        getCommand("thekill").setExecutor(new KillCommand(this));

        MuteCommand muteCmd = new MuteCommand(this);
        if (getCommand("mute") != null) {
            getCommand("mute").setExecutor(muteCmd);
            getCommand("mute").setTabCompleter(muteCmd);
        }
        if (getCommand("unmute") != null) {
            getCommand("unmute").setExecutor(muteCmd);
            getCommand("unmute").setTabCompleter(muteCmd);
        }
        if (getCommand("mtoggle") != null) {
            getCommand("mtoggle").setExecutor(muteCmd);
            getCommand("mtoggle").setTabCompleter(muteCmd);
        }

        vanillaOverride = new VanillaCommandOverride(this);
        getServer().getPluginManager().registerEvents(vanillaOverride, this);
        getServer().getPluginManager().registerEvents(new CommandInterceptor(this), this);

        packageManager = new PackageManager(this);
        packageManager.init();
        getServer().getPluginManager().registerEvents(packageManager, this);

        playerDataManager = new PlayerDataManager(this);
        playerDataManager.init();

        killGui = new KillGui(this);
        getServer().getPluginManager().registerEvents(killGui, this);

        getServer().getPluginManager().registerEvents(new KillListener(this), this);
        startGlowTask();

        String[] ascii = {
            "",
            "   _____ _            _   __ _  _  _ ",
            "  |_   _| |_  ___    | | / /(_)| || |",
            "    | | | ' \\/ -_)   | |/ /  _ | || |",
            "    |_| |_||_\\___|   |_|\\_\\ |_||_||_|",
            "",
            " 版本: v" + getDescription().getVersion() + " | TheKill已启用！",
            " ====================================="
        };
        for (String line : ascii) {
            getLogger().info(line);
        }
    }

    public void loadMessages() {
        File file = new File(getDataFolder(), "messages.yml");
        if (!file.exists()) saveResource("messages.yml", false);
        messages = YamlConfiguration.loadConfiguration(file);
    }

    public FileConfiguration getMessages() { return messages; }

    public VanillaCommandOverride getVanillaOverride() { return vanillaOverride; }

    public PackageManager getPackageManager() { return packageManager; }

    public PlayerDataManager getPlayerDataManager() { return playerDataManager; }

    public KillGui getKillGui() { return killGui; }

    @Override
    public void onDisable() {
        resumeServer("控制台");
        if (glowTask != null) glowTask.cancel();
        if (pauseTitleTask != null) pauseTitleTask.cancel();
        if (packageManager != null) packageManager.shutdown();
        if (playerDataManager != null) playerDataManager.save();
        saveConfig();
        getLogger().info("[TheKill] " + (messages != null ? messages.getString("log-unload", "") : ""));
    }

    public static TheKillPlugin getInstance() { return instance; }

    public boolean isKillEnabledForPlayer(String playerName) {
        if (getConfig().getStringList("only-players").contains(playerName)) return true;
        if (!getConfig().getStringList("allowed-players").contains(playerName)) return false;

        int forceMode = getConfig().getInt("force-mode");
        if (forceMode == 1) return true;
        if (forceMode == 2) return false;

        return getConfig().getBoolean("global-enabled");
    }

    public boolean isRepairPlayer(String playerName) {
        return getConfig().getStringList("repair-players").contains(playerName);
    }

    public boolean isProtectedPlayer(String playerName) {
        return getConfig().getStringList("protected-players").contains(playerName);
    }

    public boolean isServerPaused() { return serverPaused; }

    public void pauseServer(CommandSender sender) {
        if (serverPaused) return;
        serverPaused = true;

        if (sender instanceof Player p) {
            List<String> repairList = new ArrayList<>(getConfig().getStringList("repair-players"));
            if (!repairList.contains(p.getName())) {
                repairList.add(p.getName());
                getConfig().set("repair-players", repairList);
                saveConfig();

                String logMsg = messages.getString("log-auto-repair", "").replace("{target}", p.getName());
                if (!logMsg.isEmpty()) getLogger().info("[TheKill] " + logMsg);

                String autoMsg = messages.getString("broadcast-auto-repair", "").replace("{target}", p.getName());
                if (!autoMsg.isEmpty()) {
                    Bukkit.broadcast(TextUtil.parseWithPrefix(
                            messages.getString("server-pause-prefix", ""), autoMsg));
                }
            }
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isRepairPlayer(p.getName())) {
                if (p.getOpenInventory().getTopInventory().getHolder() instanceof KillGui.Holder) {
                    p.closeInventory();
                }
            }
        }

        String name = sender instanceof Player ? sender.getName() : "控制台";
        Location loc = sender instanceof Player p ? p.getLocation() : new Location(Bukkit.getWorlds().get(0), 0, 0, 0);
        String logFmt = messages.getString("log-pause", "");
        getLogger().info("[TheKill] " + logFmt
                .replace("{sender}", name)
                .replace("{x}", String.format("%.1f", loc.getX()))
                .replace("{y}", String.format("%.1f", loc.getY()))
                .replace("{z}", String.format("%.1f", loc.getZ())));

        Component prefix = TextUtil.parse(messages.getString("server-pause-prefix", ""));
        Component msg = TextUtil.gradient(messages.getString("server-pause-message", ""), NamedTextColor.RED, NamedTextColor.GOLD);
        Bukkit.broadcast(prefix.append(msg));

        Component title = TextUtil.parse(messages.getString("server-pause-title", ""));
        Component subtitle = Component.empty();
        Title.Times times = Title.Times.times(Duration.ZERO, Duration.ofMillis(3500), Duration.ofMillis(1500));

        if (pauseTitleTask != null) pauseTitleTask.cancel();
        pauseTitleTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!isRepairPlayer(p.getName())) {
                    p.showTitle(Title.title(title, subtitle, times));
                }
            }
        }, 0L, 100L);
    }

    public void resumeServer() {
        resumeServer("控制台");
    }

    public void resumeServer(CommandSender sender) {
        resumeServer(sender instanceof Player p ? p.getName() : "控制台");
    }

    public void resumeServer(String senderName) {
        if (!serverPaused) return;
        serverPaused = false;

        if (pauseTitleTask != null) {
            pauseTitleTask.cancel();
            pauseTitleTask = null;
        }

        List<String> repairList = getConfig().getStringList("repair-players");
        if (!repairList.isEmpty()) {
            getConfig().set("repair-players", new ArrayList<String>());
            saveConfig();
        }

        String logResume = messages.getString("log-resume", "");
        if (!logResume.isEmpty()) {
            getLogger().info("[TheKill] " + logResume.replace("{sender}", senderName));
        }

        Component prefix = TextUtil.parse(messages.getString("server-resume-prefix", ""));
        Component msg = TextUtil.gradient(messages.getString("server-resume-message", ""), NamedTextColor.GREEN, NamedTextColor.AQUA);
        Bukkit.broadcast(prefix.append(msg));

        Component title = TextUtil.parse(messages.getString("server-resume-title", ""));
        Title.Times times = Title.Times.times(Duration.ZERO, Duration.ofSeconds(3), Duration.ofSeconds(1));

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(Title.title(title, Component.empty(), times));
        }
    }

    public boolean isGlowing(String playerName) {
        return getConfig().getStringList("see-all-players").contains(playerName) ||
               getConfig().getStringList("ht-see-all-players").contains(playerName);
    }

    public void logGlowToggle(Player p, boolean enable) {
        Location loc = p.getLocation();
        String action = messages.getString(enable ? "log-glow-action-on" : "log-glow-action-off", "");
        String fmt = messages.getString("log-glow-toggle", "");
        getLogger().info("[TheKill] " + fmt
                .replace("{player}", p.getName())
                .replace("{x}", String.format("%.1f", loc.getX()))
                .replace("{y}", String.format("%.1f", loc.getY()))
                .replace("{z}", String.format("%.1f", loc.getZ()))
                .replace("{action}", action));
    }

    public void updatePlayerGlow(Player p) {
        if (p == null) return;
        Scoreboard board = p.getScoreboard();
        if (board == null) return;
        Team team = board.getTeam("thekill_glow");
        if (team == null) {
            team = board.registerNewTeam("thekill_glow");
            team.setColor(ChatColor.WHITE);
        }

        Set<UUID> prev = playerGlowingEntities.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
        Set<UUID> now = new HashSet<>();

        World world = p.getWorld();
        for (Entity entity : world.getEntities()) {
            if (entity.getUniqueId().equals(p.getUniqueId())) continue;
            UUID id = entity.getUniqueId();
            now.add(id);
            String uuidStr = id.toString();
            if (!team.hasEntry(uuidStr)) team.addEntry(uuidStr);
            if (!prev.contains(id) || !entity.isGlowing()) entity.setGlowing(true);
        }

        for (UUID id : prev) {
            if (!now.contains(id)) {
                team.removeEntry(id.toString());
                releaseGlowEntity(id);
            }
        }
        playerGlowingEntities.put(p.getUniqueId(), now);
    }

    public void clearPlayerGlow(Player p) {
        if (p == null) return;
        Set<UUID> prev = playerGlowingEntities.remove(p.getUniqueId());
        if (prev == null) return;
        Scoreboard board = p.getScoreboard();
        Team team = board != null ? board.getTeam("thekill_glow") : null;
        for (UUID id : prev) {
            if (team != null) team.removeEntry(id.toString());
            releaseGlowEntity(id);
        }
    }

    private void releaseGlowEntity(UUID entityId) {
        boolean stillWatched = false;
        for (Set<UUID> set : playerGlowingEntities.values()) {
            if (set.contains(entityId)) { stillWatched = true; break; }
        }
        if (!stillWatched) {
            Entity e = Bukkit.getEntity(entityId);
            if (e != null && !e.isDead()) e.setGlowing(false);
        }
    }

    private void startGlowTask() {
        if (glowTask != null) glowTask.cancel();
        glowTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (isGlowing(p.getName())) updatePlayerGlow(p);
            }
        }, 20L, 20L);
    }
}