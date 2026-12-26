package com.thekill;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PlayerDataManager {
    private final TheKillPlugin plugin;
    private File dataFile;
    private FileConfiguration dataConfig;
    private final Map<UUID, Long> sessionStart = new HashMap<>();

    public PlayerDataManager(TheKillPlugin plugin) {
        this.plugin = plugin;
    }

    public void init() {
        dataFile = new File(plugin.getDataFolder(), "playerdata.yml");
        if (!dataFile.exists()) {
            try {
                if (!dataFile.getParentFile().exists()) dataFile.getParentFile().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().warning("[TheKill] " + plugin.getMessages().getString("log-pd-create-failed", "").replace("{error}", e.getMessage()));
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    public void onJoin(Player player) {
        UUID uuid = player.getUniqueId();
        sessionStart.put(uuid, System.currentTimeMillis());
        String ip = (player.getAddress() != null && player.getAddress().getAddress() != null)
                ? player.getAddress().getAddress().getHostAddress() : null;
        dataConfig.set(uuid + ".name", player.getName());
        if (ip != null) dataConfig.set(uuid + ".last-ip", ip);
        dataConfig.set(uuid + ".last-login", System.currentTimeMillis());
        save();
    }

    public void onQuit(Player player) {
        UUID uuid = player.getUniqueId();
        Long start = sessionStart.remove(uuid);
        if (start != null) {
            long session = System.currentTimeMillis() - start;
            long total = dataConfig.getLong(uuid + ".total-playtime", 0);
            dataConfig.set(uuid + ".total-playtime", total + session);
            dataConfig.set(uuid + ".last-session-playtime", session);
            dataConfig.set(uuid + ".name", player.getName());
            save();
        }
    }

    public String getName(UUID uuid) {
        String name = dataConfig.getString(uuid + ".name");
        return (name == null || name.isEmpty()) ? null : name;
    }

    public String getLastIp(UUID uuid) {
        String ip = dataConfig.getString(uuid + ".last-ip");
        return (ip == null || ip.isEmpty()) ? null : ip;
    }

    public long getLastLogin(UUID uuid) {
        return dataConfig.getLong(uuid + ".last-login", 0);
    }

    public long getTotalPlaytime(UUID uuid) {
        return dataConfig.getLong(uuid + ".total-playtime", 0);
    }

    public long getLastSessionPlaytime(UUID uuid) {
        return dataConfig.getLong(uuid + ".last-session-playtime", 0);
    }

    public void save() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("[TheKill] " + plugin.getMessages().getString("log-pd-save-failed", "").replace("{error}", e.getMessage()));
        }
    }
}