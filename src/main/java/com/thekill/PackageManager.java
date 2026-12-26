package com.thekill;

import com.sun.net.httpserver.HttpServer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;

public class PackageManager implements Listener {
    private final TheKillPlugin plugin;
    private HttpServer httpServer;
    private File packagesDir;
    private boolean httpEnabled;
    private final Map<String, byte[]> hashCache = new HashMap<>();
    private final Map<String, Long> hashCacheStamp = new HashMap<>();
    private final Map<UUID, Boolean> pendingMust = new HashMap<>();

    public PackageManager(TheKillPlugin plugin) {
        this.plugin = plugin;
    }

    public void init() {
        packagesDir = new File(plugin.getDataFolder(), "packages");
        if (!packagesDir.exists()) packagesDir.mkdirs();
        httpEnabled = plugin.getConfig().getBoolean("package-http-enabled", false);
        if (httpEnabled) {
            startHttpServer();
        } else {
            plugin.getLogger().info("[TheKill] " + plugin.getMessages().getString("log-http-disabled", ""));
        }
    }

    public void shutdown() {
        if (httpServer != null) {
            httpServer.stop(0);
            httpServer = null;
        }
    }

    public boolean isHttpEnabled() {
        return httpEnabled;
    }

    public File getPackagesDir() {
        return packagesDir;
    }

    private void startHttpServer() {
        try {
            int port = plugin.getConfig().getInt("package-port", 8123);
            httpServer = HttpServer.create(new InetSocketAddress(port), 0);
            httpServer.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                if (path.startsWith("/")) path = path.substring(1);
                if (path.isEmpty() || path.contains("..") || path.contains("/")) {
                    exchange.sendResponseHeaders(404, -1);
                    exchange.close();
                    return;
                }
                File file = new File(packagesDir, path);
                if (!file.exists() || !file.isFile()) {
                    exchange.sendResponseHeaders(404, -1);
                    exchange.close();
                    return;
                }
                try {
                    if (!file.getCanonicalPath().startsWith(packagesDir.getCanonicalPath())) {
                        exchange.sendResponseHeaders(403, -1);
                        exchange.close();
                        return;
                    }
                    byte[] data = new byte[(int) file.length()];
                    try (FileInputStream fis = new FileInputStream(file)) {
                        fis.read(data);
                    }
                    exchange.getResponseHeaders().set("Content-Type", "application/zip");
                    exchange.sendResponseHeaders(200, data.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(data);
                    }
                } catch (Exception e) {
                    exchange.sendResponseHeaders(500, -1);
                }
                exchange.close();
            });
            httpServer.setExecutor(Executors.newFixedThreadPool(2));
            httpServer.start();
            plugin.getLogger().info("[TheKill] " + plugin.getMessages().getString("log-http-started", "").replace("{port}", String.valueOf(port)));
        } catch (Exception e) {
            plugin.getLogger().warning("[TheKill] " + plugin.getMessages().getString("log-http-failed", "").replace("{error}", e.getMessage()));
        }
    }

    private byte[] getHash(File file) {
        String name = file.getName();
        long stamp = file.lastModified() + file.length();
        Long cachedStamp = hashCacheStamp.get(name);
        if (hashCache.containsKey(name) && cachedStamp != null && cachedStamp == stamp) {
            return hashCache.get(name);
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            try (FileInputStream fis = new FileInputStream(file)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = fis.read(buffer)) != -1) {
                    md.update(buffer, 0, read);
                }
            }
            byte[] hash = md.digest();
            hashCache.put(name, hash);
            hashCacheStamp.put(name, stamp);
            return hash;
        } catch (Exception e) {
            return null;
        }
    }

    public void pushPackage(boolean global, List<Player> targets, String fileName, String mode, boolean must) {
        File file = new File(packagesDir, fileName);
        if (!file.exists() || !file.isFile()) return;

        long now = System.currentTimeMillis();
        ConfigurationSection root = plugin.getConfig().getConfigurationSection("package-push");
        if (root == null) root = plugin.getConfig().createSection("package-push");

        ConfigurationSection pkgSection = root.getConfigurationSection(fileName);
        if (pkgSection == null) pkgSection = root.createSection(fileName);

        if (global) {
            pkgSection.set("global.mode", mode);
            pkgSection.set("global.time", now);
            pkgSection.set("global.must", must);
            if (mode.equals("now")) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    pushToPlayer(p, fileName, file, must);
                }
            } else if (mode.equals("nextjoin")) {
                Set<String> pending = new HashSet<>();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    pending.add(p.getUniqueId().toString());
                }
                pkgSection.set("global.pending-players", new java.util.ArrayList<>(pending));
            }
        } else {
            ConfigurationSection playersSection = pkgSection.getConfigurationSection("players");
            if (playersSection == null) playersSection = pkgSection.createSection("players");
            for (Player p : targets) {
                String uuid = p.getUniqueId().toString();
                playersSection.set(uuid + ".mode", mode);
                playersSection.set(uuid + ".time", now);
                playersSection.set(uuid + ".must", must);
                if (mode.equals("now")) {
                    pushToPlayer(p, fileName, file, must);
                }
            }
        }
        plugin.saveConfig();
    }

    private void pushToPlayer(Player player, String fileName, File file, boolean must) {
        if (!player.isOnline()) return;
        if (!httpEnabled) return;
        String host = plugin.getConfig().getString("package-host", "");
        int port = plugin.getConfig().getInt("package-port", 8123);
        String url = "http://" + host + ":" + port + "/" + fileName;
        byte[] hash = getHash(file);

        Component prompt = must
                ? TextUtil.parse(plugin.getMessages().getString("package-prompt-must", ""))
                : null;

        if (must) {
            pendingMust.put(player.getUniqueId(), true);
        }
        player.setResourcePack(url, hash, prompt, false);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player player = event.getPlayer();
            if (!player.isOnline()) return;
            ConfigurationSection root = plugin.getConfig().getConfigurationSection("package-push");
            if (root == null) return;

            for (String packName : root.getKeys(false)) {
                ConfigurationSection pkgSection = root.getConfigurationSection(packName);
                if (pkgSection == null) continue;
                File file = new File(packagesDir, packName);
                if (!file.exists() || !file.isFile()) continue;

                String globalMode = pkgSection.getString("global.mode", "none");
                boolean globalMust = pkgSection.getBoolean("global.must", false);
                String uuidStr = player.getUniqueId().toString();

                if (globalMode.equals("join")) {
                    pushToPlayer(player, packName, file, globalMust);
                } else if (globalMode.equals("nextjoin")) {
                    List<String> pendingList = pkgSection.getStringList("global.pending-players");
                    if (pendingList.contains(uuidStr) || pendingList.isEmpty()) {
                        pushToPlayer(player, packName, file, globalMust);
                        pendingList.remove(uuidStr);
                        if (pendingList.isEmpty()) {
                            pkgSection.set("global.mode", "now");
                            pkgSection.set("global.time", System.currentTimeMillis());
                            pkgSection.set("global.pending-players", null);
                        } else {
                            pkgSection.set("global.pending-players", pendingList);
                        }
                        plugin.saveConfig();
                    }
                }

                if (globalMode.equals("none")) {
                    ConfigurationSection playersSection = pkgSection.getConfigurationSection("players");
                    if (playersSection != null) {
                        String pMode = playersSection.getString(uuidStr + ".mode", "none");
                        boolean pMust = playersSection.getBoolean(uuidStr + ".must", false);
                        if (pMode.equals("join")) {
                            pushToPlayer(player, packName, file, pMust);
                        } else if (pMode.equals("nextjoin")) {
                            pushToPlayer(player, packName, file, pMust);
                            playersSection.set(uuidStr + ".mode", "now");
                            playersSection.set(uuidStr + ".time", System.currentTimeMillis());
                            plugin.saveConfig();
                        }
                    }
                }
            }
        }, 20L);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        pendingMust.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onResourcePackStatus(PlayerResourcePackStatusEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        PlayerResourcePackStatusEvent.Status status = event.getStatus();
        if (status == PlayerResourcePackStatusEvent.Status.DECLINED) {
            Boolean must = pendingMust.remove(uuid);
            if (Boolean.TRUE.equals(must)) {
                kickForMust(event.getPlayer());
            }
        } else if (status == PlayerResourcePackStatusEvent.Status.FAILED_DOWNLOAD) {
            Boolean must = pendingMust.remove(uuid);
            if (Boolean.TRUE.equals(must)) {
                kickForMust(event.getPlayer());
            }
        } else if (status == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED
                || status == PlayerResourcePackStatusEvent.Status.ACCEPTED) {
            pendingMust.remove(uuid);
        }
    }

    private void kickForMust(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                player.kick(TextUtil.parse(plugin.getMessages().getString("package-kick-reason", "")));
            }
        });
    }
}