package com.thekill;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class KillGui implements Listener {
    private final TheKillPlugin plugin;

    public KillGui(TheKillPlugin plugin) {
        this.plugin = plugin;
    }

    public static class Holder implements InventoryHolder {
        final String type;
        final Map<Integer, String> data = new HashMap<>();
        String target;
        Inventory inv;

        Holder(String type) { this.type = type; }

        @Override
        public Inventory getInventory() { return inv; }
    }

    private String msg(String key) {
        return plugin.getMessages().getString(key, "");
    }

    private void send(CommandSender s, String raw) {
        s.sendMessage(TextUtil.parseWithPrefix(plugin.getMessages().getString("server-prefix", ""), raw));
    }

    private String fmt(String key, String... pairs) {
        String s = msg(key);
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            s = s.replace(pairs[i], pairs[i + 1]);
        }
        return s;
    }

    private void logInfo(String key, String... pairs) {
        String text = msg(key);
        if (text.isEmpty()) return;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            text = text.replace(pairs[i], pairs[i + 1]);
        }
        Bukkit.getLogger().info("[TheKill] " + text);
    }

    private List<Component> loreList(String key, String... pairs) {
        List<String> rawList = plugin.getMessages().getStringList(key);
        List<Component> list = new ArrayList<>();
        for (String s : rawList) {
            for (int i = 0; i + 1 < pairs.length; i += 2) {
                s = s.replace(pairs[i], pairs[i + 1]);
            }
            list.add(TextUtil.parse(s));
        }
        return list;
    }

    private ItemStack item(Material mat, String name, List<Component> lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parse(name));
            if (lore != null && !lore.isEmpty()) meta.lore(lore);
            it.setItemMeta(meta);
        }
        return it;
    }

    private ItemStack item(Material mat, String name) {
        return item(mat, name, Collections.emptyList());
    }

    private ItemStack head(Player target, String name, List<Component> lore) {
        ItemStack it = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) it.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(target);
            meta.displayName(TextUtil.parse(name));
            if (lore != null && !lore.isEmpty()) meta.lore(lore);
            it.setItemMeta(meta);
        }
        return it;
    }

    private void fill(Inventory inv) {
        ItemStack filler = item(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack cur = inv.getItem(i);
            if (cur == null || cur.getType() == Material.AIR) inv.setItem(i, filler);
        }
    }

    private boolean isAllowed(Player p) {
        return p.isOp() || plugin.getConfig().getStringList("gui-players").contains(p.getName());
    }

    private Inventory create(String type, String title, int size) {
        Holder h = new Holder(type);
        Inventory inv = Bukkit.createInventory(h, size, TextUtil.parse(title));
        h.inv = inv;
        return inv;
    }

    public boolean handleCommand(CommandSender sender, String[] args) {
        if (sender instanceof Player p) {
            if (!isAllowed(p)) {
                send(p, msg("gui-no-permission"));
                return true;
            }
            if (args.length == 0) {
                openMain(p);
            } else {
                send(p, msg("gui-use-click"));
            }
            return true;
        }

        if (args.length == 0) {
            printRoot(sender);
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "1", "pause" -> togglePause(sender);
            case "2", "global" -> toggleGlobal(sender);
            case "3", "force" -> cycleForce(sender);
            case "4", "mute" -> {
                if (args.length < 2) printListConsole(sender, "gui-title-mute", "muted-players", "gui-status-muted", "gui-status-unmuted", "mute");
                else toggleMute(sender, args[1]);
            }
            case "5", "protect" -> {
                if (args.length < 2) printListConsole(sender, "gui-title-protect", "protected-players", "gui-status-protected", "gui-status-unprotected", "protect");
                else toggleProtect(sender, args[1]);
            }
            case "6", "players" -> {
                if (args.length < 2) printPlayersConsole(sender);
                else printPlayerData(sender, args[1]);
            }
            case "7", "repair" -> {
                if (args.length < 2) printListConsole(sender, "gui-title-repair", "repair-players", "gui-status-repair", "gui-status-normal", "repair");
                else toggleRepair(sender, args[1]);
            }
            case "8", "packages" -> printPackagesConsole(sender);
            case "9", "reload" -> {
                plugin.reloadConfig();
                plugin.loadMessages();
                send(sender, msg("config-reloaded"));
                logInfo("log-gui-reload", "{player}", sender.getName());
            }
            case "0", "close" -> send(sender, msg("gui-closed"));
            default -> printRoot(sender);
        }
        return true;
    }

    public void openMain(Player p) {
        Inventory inv = create("main", msg("gui-title-main"), 54);
        boolean paused = plugin.isServerPaused();
        boolean global = plugin.getConfig().getBoolean("global-enabled", true);
        int force = plugin.getConfig().getInt("force-mode", 0);
        boolean glow = plugin.isGlowing(p.getName());

        inv.setItem(10, item(Material.NETHERITE_SWORD, msg("gui-item-kill-name"), loreList("gui-item-kill-lore")));
        inv.setItem(11, item(Material.DIAMOND_SWORD, msg("gui-item-kickban-name"), loreList("gui-item-kickban-lore")));
        inv.setItem(12, item(Material.CLOCK, msg("gui-item-pause-name"),
                loreList("gui-item-pause-lore", "{status}", paused ? msg("gui-status-paused") : msg("gui-status-running"))));
        inv.setItem(13, item(Material.COMPASS, msg("gui-item-global-name"),
                loreList("gui-item-global-lore",
                        "{global}", global ? msg("gui-status-on") : msg("gui-status-off"),
                        "{force}", msg("gui-force-" + force))));
        inv.setItem(14, item(Material.GLOW_INK_SAC, msg("gui-item-glow-name"),
                loreList("gui-item-glow-lore", "{status}", glow ? msg("gui-status-on") : msg("gui-status-off"))));
        inv.setItem(15, item(Material.BOOK, msg("gui-item-mute-name"), loreList("gui-item-mute-lore")));
        inv.setItem(16, item(Material.SHIELD, msg("gui-item-protect-name"), loreList("gui-item-protect-lore")));
        inv.setItem(20, item(Material.PLAYER_HEAD, msg("gui-item-players-name"), loreList("gui-item-players-lore")));
        inv.setItem(21, item(Material.ANVIL, msg("gui-item-repair-name"), loreList("gui-item-repair-lore")));
        inv.setItem(22, item(Material.CHEST, msg("gui-item-packages-name"), loreList("gui-item-packages-lore")));
        inv.setItem(24, item(Material.REDSTONE, msg("gui-item-reload-name"), loreList("gui-item-reload-lore")));
        inv.setItem(31, item(Material.BARRIER, msg("gui-item-close-name"), loreList("gui-item-close-lore")));
        fill(inv);
        p.openInventory(inv);
    }

    private void openPlayerList(Player viewer, String type, String titleKey) {
        Inventory inv = create(type, msg(titleKey), 54);
        Holder h = (Holder) inv.getHolder();
        int i = 0;
        for (Player tp : Bukkit.getOnlinePlayers()) {
            if (i >= 45) break;
            h.data.put(i, tp.getName());
            String status = "";
            if (type.equals("mute")) {
                status = plugin.getConfig().getStringList("muted-players").contains(tp.getName()) ? msg("gui-status-muted") : msg("gui-status-unmuted");
            } else if (type.equals("protect")) {
                status = plugin.getConfig().getStringList("protected-players").contains(tp.getName()) ? msg("gui-status-protected") : msg("gui-status-unprotected");
            } else if (type.equals("repair")) {
                status = plugin.getConfig().getStringList("repair-players").contains(tp.getName()) ? msg("gui-status-repair") : msg("gui-status-normal");
            }
            List<Component> lore = new ArrayList<>();
            if (!status.isEmpty()) lore.add(TextUtil.parse(msg("gui-item-player-head-lore-status").replace("{status}", status)));
            if (type.equals("mute")) lore.add(TextUtil.parse(msg("gui-item-player-head-lore-mute")));
            else if (type.equals("protect")) lore.add(TextUtil.parse(msg("gui-item-player-head-lore-protect")));
            else if (type.equals("repair")) lore.add(TextUtil.parse(msg("gui-item-player-head-lore-repair")));
            else lore.add(TextUtil.parse(msg("gui-item-player-head-lore-open")));
            inv.setItem(i, head(tp, "&f" + tp.getName(), lore));
            i++;
        }
        inv.setItem(49, item(Material.ARROW, msg("gui-item-back-name"), loreList("gui-item-back-lore")));
        fill(inv);
        viewer.openInventory(inv);
    }

    private void openPlayerActions(Player viewer, Player target) {
        Inventory inv = create("player_actions", msg("gui-title-player-actions").replace("{player}", target.getName()), 54);
        Holder h = (Holder) inv.getHolder();
        h.target = target.getName();
        inv.setItem(10, item(Material.NETHERITE_SWORD, msg("gui-action-give-kill-name"), loreList("gui-action-give-kill-lore")));
        inv.setItem(11, item(Material.DIAMOND_SWORD, msg("gui-action-give-kickban-name"), loreList("gui-action-give-kickban-lore")));
        inv.setItem(12, item(Material.BOOK, msg("gui-action-toggle-mute-name"), loreList("gui-action-toggle-mute-lore")));
        inv.setItem(13, item(Material.SHIELD, msg("gui-action-toggle-protect-name"), loreList("gui-action-toggle-protect-lore")));
        inv.setItem(14, item(Material.GLOW_INK_SAC, msg("gui-action-toggle-glow-name"), loreList("gui-action-toggle-glow-lore")));
        inv.setItem(15, item(Material.PAPER, msg("gui-action-view-data-name"), loreList("gui-action-view-data-lore")));
        inv.setItem(49, item(Material.ARROW, msg("gui-item-back-name"), loreList("gui-item-back-lore")));
        fill(inv);
        viewer.openInventory(inv);
    }

    private void openPackages(Player p) {
        Inventory inv = create("packages", msg("gui-title-packages"), 54);
        ConfigurationSection root = plugin.getConfig().getConfigurationSection("package-push");
        int i = 0;
        if (root != null) {
            for (String name : root.getKeys(false)) {
                if (i >= 45) break;
                ConfigurationSection pkg = root.getConfigurationSection(name);
                String globalMode = pkg != null ? pkg.getString("global.mode", "none") : "none";
                long time = pkg != null ? pkg.getLong("global.time", 0) : 0;
                List<Component> lore = new ArrayList<>();
                lore.add(TextUtil.parse(msg("gui-package-lore-global").replace("{global}", modeLabel(globalMode))));
                if (time > 0) lore.add(TextUtil.parse(msg("gui-package-lore-time").replace("{time}", formatTime(time))));
                inv.setItem(i++, item(Material.PAPER, msg("gui-package-name").replace("{name}", name), lore));
            }
        }
        if (i == 0) {
            inv.setItem(22, item(Material.BARRIER, msg("gui-package-none")));
        }
        inv.setItem(49, item(Material.ARROW, msg("gui-item-back-name"), loreList("gui-item-back-lore")));
        fill(inv);
        p.openInventory(inv);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (!isAllowed(p)) {
            p.closeInventory();
            send(p, msg("gui-no-permission"));
            return;
        }
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(p.getName())) {
            p.closeInventory();
            send(p, msg("gui-paused-denied"));
            return;
        }
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= e.getInventory().getSize()) return;

        switch (h.type) {
            case "main" -> handleMain(p, slot, e.isRightClick());
            case "mute" -> {
                String t = h.data.get(slot);
                if (t != null) { toggleMute(p, t); openPlayerList(p, "mute", "gui-title-mute"); }
                else if (slot == 49) openMain(p);
            }
            case "protect" -> {
                String t = h.data.get(slot);
                if (t != null) { toggleProtect(p, t); openPlayerList(p, "protect", "gui-title-protect"); }
                else if (slot == 49) openMain(p);
            }
            case "repair" -> {
                String t = h.data.get(slot);
                if (t != null) { toggleRepair(p, t); openPlayerList(p, "repair", "gui-title-repair"); }
                else if (slot == 49) openMain(p);
            }
            case "players" -> {
                String t = h.data.get(slot);
                if (t != null) {
                    Player tp = Bukkit.getPlayerExact(t);
                    if (tp != null) openPlayerActions(p, tp);
                    else send(p, msg("gui-player-offline"));
                } else if (slot == 49) openMain(p);
            }
            case "player_actions" -> handlePlayerAction(p, h, slot);
            case "packages" -> { if (slot == 49) openMain(p); }
        }
    }

    private void handleMain(Player p, int slot, boolean right) {
        switch (slot) {
            case 10 -> {
                p.getInventory().addItem(KillUtil.createKillSword());
                send(p, fmt("gui-given-kill", "{target}", p.getName()));
                logInfo("log-gui-give-kill-self", "{player}", p.getName());
            }
            case 11 -> {
                p.getInventory().addItem(KillUtil.createKickBanSword());
                send(p, fmt("gui-given-kickban", "{target}", p.getName()));
                logInfo("log-gui-give-kickban-self", "{player}", p.getName());
            }
            case 12 -> { togglePause(p); openMain(p); }
            case 13 -> { if (right) cycleForce(p); else toggleGlobal(p); openMain(p); }
            case 14 -> { toggleGlow(p, p.getName()); openMain(p); }
            case 15 -> openPlayerList(p, "mute", "gui-title-mute");
            case 16 -> openPlayerList(p, "protect", "gui-title-protect");
            case 20 -> openPlayerList(p, "players", "gui-title-players");
            case 21 -> openPlayerList(p, "repair", "gui-title-repair");
            case 22 -> openPackages(p);
            case 24 -> {
                if (p.isOp()) {
                    plugin.reloadConfig();
                    plugin.loadMessages();
                    send(p, msg("config-reloaded"));
                    logInfo("log-gui-reload", "{player}", p.getName());
                    openMain(p);
                } else {
                    send(p, msg("gui-no-permission"));
                }
            }
            case 31 -> p.closeInventory();
        }
    }

    private void handlePlayerAction(Player p, Holder h, int slot) {
        String t = h.target;
        if (t == null) return;
        if (slot == 49) {
            openPlayerList(p, "players", "gui-title-players");
            return;
        }
        Player tp = Bukkit.getPlayerExact(t);
        if (slot >= 10 && slot <= 15 && tp == null) {
            send(p, msg("gui-player-offline"));
            return;
        }
        switch (slot) {
            case 10 -> {
                if (tp != null) {
                    tp.getInventory().addItem(KillUtil.createKillSword());
                    send(p, fmt("gui-given-kill", "{target}", t));
                    logInfo("log-gui-give-kill-target", "{player}", p.getName(), "{target}", t);
                }
            }
            case 11 -> {
                if (tp != null) {
                    tp.getInventory().addItem(KillUtil.createKickBanSword());
                    send(p, fmt("gui-given-kickban", "{target}", t));
                    logInfo("log-gui-give-kickban-target", "{player}", p.getName(), "{target}", t);
                }
            }
            case 12 -> {
                if (tp != null) { toggleMute(p, t); openPlayerActions(p, tp); }
            }
            case 13 -> {
                if (tp != null) { toggleProtect(p, t); openPlayerActions(p, tp); }
            }
            case 14 -> {
                if (tp != null) { toggleGlow(p, t); openPlayerActions(p, tp); }
            }
            case 15 -> {
                printPlayerData(p, t);
                logInfo("log-gui-view-data", "{player}", p.getName(), "{target}", t);
                p.closeInventory();
            }
        }
    }

    private void togglePause(CommandSender s) {
        if (plugin.isServerPaused()) {
            plugin.resumeServer(s);
        } else {
            plugin.pauseServer(s);
        }
        send(s, fmt("gui-pause-changed", "{status}", plugin.isServerPaused() ? msg("gui-status-paused") : msg("gui-status-running")));
    }

    private void toggleGlobal(CommandSender s) {
        boolean cur = plugin.getConfig().getBoolean("global-enabled", true);
        boolean now = !cur;
        plugin.getConfig().set("global-enabled", now);
        plugin.saveConfig();
        send(s, fmt("gui-global-toggled", "{status}", now ? msg("gui-status-on") : msg("gui-status-off")));
        logInfo(now ? "log-gui-global-on" : "log-gui-global-off", "{player}", s.getName());
    }

    private void cycleForce(CommandSender s) {
        int cur = plugin.getConfig().getInt("force-mode", 0);
        int next = (cur + 1) % 3;
        plugin.getConfig().set("force-mode", next);
        plugin.saveConfig();
        send(s, fmt("gui-force-changed", "{mode}", msg("gui-force-" + next)));
        logInfo("log-gui-force", "{player}", s.getName(), "{mode}", msg("gui-force-" + next));
    }

    private void toggleList(CommandSender s, String configKey, String name, String resultKey, String onKey, String offKey, String logOnKey, String logOffKey) {
        List<String> list = new ArrayList<>(plugin.getConfig().getStringList(configKey));
        boolean added;
        if (list.contains(name)) {
            list.remove(name);
            added = false;
        } else {
            list.add(name);
            added = true;
        }
        plugin.getConfig().set(configKey, list);
        plugin.saveConfig();
        send(s, fmt(resultKey, "{target}", name, "{status}", added ? msg(onKey) : msg(offKey)));
        logInfo(added ? logOnKey : logOffKey, "{player}", s.getName(), "{target}", name);
    }

    private void toggleMute(CommandSender s, String name) {
        toggleList(s, "muted-players", name, "gui-toggled-mute", "gui-status-muted", "gui-status-unmuted", "log-gui-mute-on", "log-gui-mute-off");
    }

    private void toggleProtect(CommandSender s, String name) {
        toggleList(s, "protected-players", name, "gui-toggled-protect", "gui-status-protected", "gui-status-unprotected", "log-gui-protect-on", "log-gui-protect-off");
    }

    private void toggleRepair(CommandSender s, String name) {
        toggleList(s, "repair-players", name, "gui-toggled-repair", "gui-status-repair", "gui-status-normal", "log-gui-repair-on", "log-gui-repair-off");
    }

    private void toggleGlow(CommandSender s, String name) {
        if (plugin.getConfig().getStringList("ht-see-all-players").contains(name)) {
            send(s, fmt("forced-glow-on", "{target}", name));
            return;
        }
        List<String> list = new ArrayList<>(plugin.getConfig().getStringList("see-all-players"));
        boolean on;
        if (list.contains(name)) {
            list.remove(name);
            on = false;
        } else {
            list.add(name);
            on = true;
        }
        plugin.getConfig().set("see-all-players", list);
        plugin.saveConfig();
        Player tp = Bukkit.getPlayerExact(name);
        if (tp != null) {
            if (on) { plugin.updatePlayerGlow(tp); plugin.logGlowToggle(tp, true); }
            else { plugin.clearPlayerGlow(tp); plugin.logGlowToggle(tp, false); }
        }
        send(s, fmt("gui-toggled-glow", "{target}", name, "{status}", on ? msg("gui-status-on") : msg("gui-status-off")));
        logInfo(on ? "log-gui-glow-on" : "log-gui-glow-off", "{player}", s.getName(), "{target}", name);
    }

    private void printRoot(CommandSender s) {
        String global = plugin.getConfig().getBoolean("global-enabled", true) ? msg("gui-status-on") : msg("gui-status-off");
        String paused = plugin.isServerPaused() ? msg("gui-status-paused") : msg("gui-status-running");
        String force = msg("gui-force-" + plugin.getConfig().getInt("force-mode", 0));
        s.sendMessage(TextUtil.parse(msg("gui-console-header")));
        for (String line : plugin.getMessages().getStringList("gui-console-root")) {
            s.sendMessage(TextUtil.parse(line
                    .replace("{global}", global)
                    .replace("{paused}", paused)
                    .replace("{force}", force)));
        }
        s.sendMessage(TextUtil.parse(msg("gui-console-hint")));
    }

    private void printListConsole(CommandSender s, String titleKey, String configKey, String onKey, String offKey, String cmd) {
        s.sendMessage(TextUtil.parse(msg(titleKey)));
        List<String> list = plugin.getConfig().getStringList(configKey);
        int i = 1;
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean on = list.contains(p.getName());
            s.sendMessage(TextUtil.parse(msg("gui-console-item")
                    .replace("{index}", String.valueOf(i++))
                    .replace("{name}", p.getName())
                    .replace("{status}", on ? msg(onKey) : msg(offKey))
                    .replace("{cmd}", cmd)));
        }
        if (i == 1) s.sendMessage(TextUtil.parse(msg("gui-no-players")));
        s.sendMessage(TextUtil.parse(msg("gui-console-hint")));
    }

    private void printPlayersConsole(CommandSender s) {
        s.sendMessage(TextUtil.parse(msg("gui-title-players")));
        int i = 1;
        for (Player p : Bukkit.getOnlinePlayers()) {
            s.sendMessage(TextUtil.parse(msg("gui-console-player-item")
                    .replace("{index}", String.valueOf(i++))
                    .replace("{name}", p.getName())));
        }
        if (i == 1) s.sendMessage(TextUtil.parse(msg("gui-no-players")));
        s.sendMessage(TextUtil.parse(msg("gui-console-player-hint")));
    }

    private void printPackagesConsole(CommandSender s) {
        s.sendMessage(TextUtil.parse(msg("gui-title-packages")));
        ConfigurationSection root = plugin.getConfig().getConfigurationSection("package-push");
        int count = 0;
        if (root != null) {
            for (String name : root.getKeys(false)) {
                ConfigurationSection pkg = root.getConfigurationSection(name);
                String globalMode = pkg != null ? pkg.getString("global.mode", "none") : "none";
                s.sendMessage(TextUtil.parse(msg("gui-console-package-item")
                        .replace("{name}", name)
                        .replace("{status}", modeLabel(globalMode))));
                count++;
            }
        }
        if (count == 0) s.sendMessage(TextUtil.parse(msg("gui-package-none")));
    }

    private void printPlayerData(CommandSender sender, String name) {
        Player online = Bukkit.getPlayerExact(name);
        OfflinePlayer op = online != null ? online : Bukkit.getOfflinePlayer(name);
        if (online == null && (op == null || !op.hasPlayedBefore())) {
            send(sender, msg("allplayerlist-player-not-found"));
            return;
        }
        PlayerDataManager pdm = plugin.getPlayerDataManager();
        UUID uuid = op.getUniqueId();
        String pName = op.getName() != null ? op.getName() : pdm.getName(uuid);
        if (pName == null) pName = msg("unknown-player");
        String ip = pdm.getLastIp(uuid);
        if (ip == null) ip = msg("unknown-ip");

        sender.sendMessage(TextUtil.parse(msg("allplayerlist-header").replace("{name}", pName)));
        sender.sendMessage(TextUtil.parse(msg("allplayerlist-line1").replace("{uuid}", uuid.toString()).replace("{ip}", ip)));
        long lastLogin = pdm.getLastLogin(uuid);
        String lastLoginStr = lastLogin > 0 ? formatTime(lastLogin) : msg("unknown-time");
        sender.sendMessage(TextUtil.parse(msg("allplayerlist-line2")
                .replace("{alltime}", formatDuration(pdm.getTotalPlaytime(uuid)))
                .replace("{jointime}", lastLoginStr)
                .replace("{time}", formatDuration(pdm.getLastSessionPlaytime(uuid)))));
        sender.sendMessage(TextUtil.parse(msg("allplayerlist-line3")));

        List<String> packs = getEffectivePacks(uuid);
        if (packs.isEmpty()) {
            sender.sendMessage(TextUtil.parse(msg("allplayerlist-pack-none")));
        } else {
            for (String pack : packs) {
                sender.sendMessage(TextUtil.parse(msg("allplayerlist-pack").replace("{pack}", pack)));
            }
        }
    }

    private List<String> getEffectivePacks(UUID uuid) {
        List<String> result = new ArrayList<>();
        String fmt = msg("allplayerlist-pack-format");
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

    private String modeLabel(String mode) {
        switch (mode) {
            case "now": return msg("package-list-mode-now");
            case "join": return msg("package-list-mode-join");
            case "nextjoin": return msg("package-list-mode-nextjoin");
            default: return mode;
        }
    }

    private String formatTime(long ms) {
        return new SimpleDateFormat(plugin.getMessages().getString("time-format", "yyyy-MM-dd HH:mm")).format(new Date(ms));
    }

    private String formatDuration(long ms) {
        if (ms <= 0) return msg("duration-zero");
        long seconds = ms / 1000;
        long days = seconds / 86400; seconds %= 86400;
        long hours = seconds / 3600; seconds %= 3600;
        long minutes = seconds / 60; seconds %= 60;
        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(msg("duration-day").replace("{n}", String.valueOf(days)));
        if (hours > 0) sb.append(msg("duration-hour").replace("{n}", String.valueOf(hours)));
        if (minutes > 0) sb.append(msg("duration-minute").replace("{n}", String.valueOf(minutes)));
        if (seconds > 0) sb.append(msg("duration-second").replace("{n}", String.valueOf(seconds)));
        return sb.toString().trim();
    }
}