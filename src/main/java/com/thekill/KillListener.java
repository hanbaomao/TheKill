package com.thekill;

import io.papermc.paper.event.entity.EntityMoveEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.command.BlockCommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Damageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class KillListener implements Listener {
    private final TheKillPlugin plugin;
    private final Set<UUID> killedByPlugin = new HashSet<>();

    public KillListener(TheKillPlugin plugin) { this.plugin = plugin; }

    private Component prefixed(String raw) {
        return TextUtil.parseWithPrefix(plugin.getMessages().getString("server-prefix", ""), raw);
    }

    private void send(Player p, String raw) { p.sendMessage(prefixed(raw)); }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (plugin.isGlowing(event.getPlayer().getName())) plugin.updatePlayerGlow(event.getPlayer());
        plugin.getPlayerDataManager().onJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.clearPlayerGlow(event.getPlayer());
        plugin.getPlayerDataManager().onQuit(event.getPlayer());
    }

    private Entity getTarget(Player player) {
        RayTraceResult result = player.getWorld().rayTraceEntities(player.getEyeLocation(), player.getEyeLocation().getDirection(), 512.0, 1.0, entity -> !entity.getUniqueId().equals(player.getUniqueId()));
        if (result != null && result.getHitEntity() != null) return result.getHitEntity();

        double minAngle = 0.5, minDist = 5.0;
        Entity target = null;
        for (Entity e : player.getNearbyEntities(4, 4, 4)) {
            if (e.getUniqueId().equals(player.getUniqueId()) || e.isDead()) continue;
            Vector dir = player.getEyeLocation().getDirection();
            Vector toEnt = e.getLocation().add(0, e.getHeight() / 2.0, 0).toVector().subtract(player.getEyeLocation().toVector());
            double dist = toEnt.length();
            if (dist <= 4.0) {
                double angle = dir.angle(toEnt);
                if (angle < minAngle && dist < minDist) { minAngle = angle; minDist = dist; target = e; }
            }
        }
        return target;
    }

    @EventHandler
    public void onPlayerSwing(PlayerAnimationEvent event) {
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();

        if (plugin.isServerPaused() && !plugin.isRepairPlayer(player.getName())) return;
        FileConfiguration msg = plugin.getMessages();

        if (KillUtil.isKillSword(item) && plugin.isKillEnabledForPlayer(player.getName())) {
            Entity target = getTarget(player);
            if (target != null) executeKill(player, target);
        } else if (KillUtil.isKickBanSword(item) && plugin.getConfig().getStringList("kickban-players").contains(player.getName())) {
            Entity target = getTarget(player);
            if (target instanceof Player targetPlayer) {
                logKickBanAction(player, targetPlayer, true);
                String reason = msg.getString("ban-reason");
                String banMsgStr = msg.getString("ban-message").replace("{reason}", reason);
                String coloredBanMsg = ChatColor.translateAlternateColorCodes('&', banMsgStr);
                Bukkit.getBanList(BanList.Type.NAME).addBan(targetPlayer.getName(), coloredBanMsg, (Date) null, player.getName());
                targetPlayer.kick(TextUtil.parse(banMsgStr));
            }
        }
    }

    @EventHandler
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR && event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();
        FileConfiguration msg = plugin.getMessages();

        if (KillUtil.isKickBanSword(item)) {
            event.setCancelled(true);
            if (plugin.isServerPaused() && !plugin.isRepairPlayer(player.getName())) return;
            if (!plugin.getConfig().getStringList("kickban-players").contains(player.getName())) return;
            Entity target = getTarget(player);
            if (target instanceof Player targetPlayer) {
                logKickBanAction(player, targetPlayer, false);
                String reason = msg.getString("ban-reason");
                targetPlayer.kick(TextUtil.parse(msg.getString("kick-message").replace("{reason}", reason)));
            }
            return;
        }

        if (plugin.isServerPaused() && !plugin.isRepairPlayer(player.getName())) {
            event.setCancelled(true);
            return;
        }

        boolean isKillSword = KillUtil.isKillSword(item);
        boolean hasKillPermission = plugin.isKillEnabledForPlayer(player.getName());
        if (!isKillSword || !hasKillPermission) return;

        float pitch = player.getLocation().getPitch();
        if (pitch <= -85.0f) {
            event.setCancelled(true);
            if (!plugin.isServerPaused()) plugin.pauseServer(player);
        } else if (pitch >= 85.0f) {
            event.setCancelled(true);
            String playerName = player.getName();
            if (plugin.isGlowing(playerName)) {
                if (plugin.getConfig().getStringList("ht-see-all-players").contains(playerName)) {
                    send(player, msg.getString("forced-glow-on")); return;
                }
                List<String> list = plugin.getConfig().getStringList("see-all-players");
                list.remove(playerName); plugin.getConfig().set("see-all-players", list); plugin.saveConfig();
                plugin.clearPlayerGlow(player); plugin.logGlowToggle(player, false);
                send(player, msg.getString("glow-off").replace("{target}", playerName));
            } else {
                List<String> list = plugin.getConfig().getStringList("see-all-players");
                if (!list.contains(playerName)) { list.add(playerName); plugin.getConfig().set("see-all-players", list); plugin.saveConfig(); }
                plugin.updatePlayerGlow(player); plugin.logGlowToggle(player, true);
                send(player, msg.getString("glow-on").replace("{target}", playerName));
            }
        }
    }

    private void executeKill(Player killer, Entity target) {
        if (target.isDead()) return;
        killedByPlugin.add(target.getUniqueId());
        Location pLoc = killer.getLocation(), tLoc = target.getLocation();

        String targetNameForLog;
        if (target instanceof Player) targetNameForLog = target.getName();
        else if (target.customName() != null) targetNameForLog = PlainTextComponentSerializer.plainText().serialize(target.customName());
        else targetNameForLog = target.getType().name();

        FileConfiguration msg = plugin.getMessages();
        String logFmt = msg.getString("log-kill-action");
        Bukkit.getLogger().info("[TheKill] " + logFmt
                .replace("{killer}", killer.getName())
                .replace("{kx}", String.format("%.1f", pLoc.getX()))
                .replace("{ky}", String.format("%.1f", pLoc.getY()))
                .replace("{kz}", String.format("%.1f", pLoc.getZ()))
                .replace("{target}", targetNameForLog)
                .replace("{tx}", String.format("%.1f", tLoc.getX()))
                .replace("{ty}", String.format("%.1f", tLoc.getY()))
                .replace("{tz}", String.format("%.1f", tLoc.getZ())));

        Component nameComp;
        if (target instanceof Player) nameComp = Component.text(target.getName()).color(NamedTextColor.RED);
        else if (target.customName() != null) nameComp = Component.text(PlainTextComponentSerializer.plainText().serialize(target.customName())).color(NamedTextColor.RED);
        else nameComp = Component.translatable(target.getType().translationKey()).color(NamedTextColor.RED);

        String bcastFormat = msg.getString("broadcast-kill");
        String[] parts = bcastFormat.split("\\{target\\}", -1);
        Component prefix = TextUtil.parse(msg.getString("server-prefix", ""));
        Component bcastComp = prefix.append(TextUtil.parse(parts[0])).append(nameComp);
        if (parts.length > 1) bcastComp = bcastComp.append(TextUtil.parse(parts[1]));
        Bukkit.broadcast(bcastComp);

        if (target instanceof Player targetPlayer) {
            if (targetPlayer.getGameMode() == GameMode.CREATIVE || targetPlayer.getGameMode() == GameMode.SPECTATOR) targetPlayer.setGameMode(GameMode.SURVIVAL);
            targetPlayer.setHealth(0);
        } else if (target instanceof Damageable damageable) {
            damageable.setHealth(0);
        } else {
            target.remove();
            killedByPlugin.remove(target.getUniqueId());
        }
    }

    private void logKickBanAction(Player player, Player target, boolean isBan) {
        Location pLoc = player.getLocation(), tLoc = target.getLocation();
        FileConfiguration msg = plugin.getMessages();
        String logFmt = msg.getString(isBan ? "log-kb-action-ban" : "log-kb-action-kick");
        Bukkit.getLogger().warning("[TheKill] " + logFmt
                .replace("{player}", player.getName())
                .replace("{px}", String.format("%.1f", pLoc.getX()))
                .replace("{py}", String.format("%.1f", pLoc.getY()))
                .replace("{pz}", String.format("%.1f", pLoc.getZ()))
                .replace("{target}", target.getName())
                .replace("{tx}", String.format("%.1f", tLoc.getX()))
                .replace("{ty}", String.format("%.1f", tLoc.getY()))
                .replace("{tz}", String.format("%.1f", tLoc.getZ())));

        String bcastFormat = msg.getString(isBan ? "broadcast-ban" : "broadcast-kick");
        String[] parts = bcastFormat.split("\\{target\\}", -1);
        Component prefix = TextUtil.parse(msg.getString("server-prefix", ""));
        Component bcastComp = prefix.append(TextUtil.parse(parts[0])).append(Component.text(target.getName()).color(NamedTextColor.RED));
        if (parts.length > 1) bcastComp = bcastComp.append(TextUtil.parse(parts[1]));
        Bukkit.broadcast(bcastComp);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (killedByPlugin.remove(event.getEntity().getUniqueId())) event.deathMessage(null);
    }
    @EventHandler(priority = EventPriority.LOWEST)
    public void onEntityDeath(EntityDeathEvent event) {
        killedByPlugin.remove(event.getEntity().getUniqueId());
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = false)
    public void onMeleeDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(player.getName())) {
            event.setCancelled(true);
            return;
        }
        if (!KillUtil.isKillSword(player.getInventory().getItemInMainHand()) || !plugin.isKillEnabledForPlayer(player.getName())) return;
        executeKill(player, event.getEntity());
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(event.getPlayer().getName())) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player p && plugin.isServerPaused() && !plugin.isRepairPlayer(p.getName())) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDropItem(PlayerDropItemEvent event) {
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(event.getPlayer().getName())) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOWEST)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(event.getPlayer().getName())) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(event.getPlayer().getName())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(event.getPlayer().getName())) {
            event.setCancelled(true);
            send(event.getPlayer(), plugin.getMessages().getString("paused-chat"));
            return;
        }
        if (plugin.getConfig().getStringList("muted-players").contains(event.getPlayer().getName())) {
            event.setCancelled(true);
            send(event.getPlayer(), plugin.getMessages().getString("muted-chat"));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(event.getPlayer().getName())) {
            event.setCancelled(true);
            send(event.getPlayer(), plugin.getMessages().getString("paused-command"));
            return;
        }
        if (plugin.getConfig().getStringList("muted-players").contains(event.getPlayer().getName())) {
            String message = event.getMessage();
            if (message.startsWith("/")) {
                String[] parts = message.substring(1).trim().split("\\s+");
                if (parts.length > 0) {
                    String cmd = parts[0].toLowerCase();
                    if (cmd.startsWith("minecraft:")) cmd = cmd.substring("minecraft:".length());
                    switch (cmd) {
                        case "say", "me", "msg", "tell", "w", "whisper", "tellraw", "teammsg", "tm" -> {
                            event.setCancelled(true);
                            send(event.getPlayer(), plugin.getMessages().getString("muted-chat"));
                            return;
                        }
                    }
                }
            }
        }
        if (!plugin.isProtectedPlayer(event.getPlayer().getName())) {
            String message = event.getMessage();
            if (message.startsWith("/")) {
                String[] tokens = message.substring(1).trim().split("\\s+");
                if (isProtectedCommandTarget(tokens)) {
                    event.setCancelled(true);
                    send(event.getPlayer(), plugin.getMessages().getString("protect-denied"));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(event.getPlayer().getName())) {
            Location from = event.getFrom(), to = event.getTo();
            if (to == null) return;
            if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) { event.setTo(from); event.getPlayer().teleport(from); }
        }
    }
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onVehicleMove(VehicleMoveEvent event) {
        if (plugin.isServerPaused()) {
            for (Entity passenger : event.getVehicle().getPassengers()) {
                if (passenger instanceof Player p && !plugin.isRepairPlayer(p.getName())) { event.getVehicle().teleport(event.getFrom()); break; }
            }
        }
    }
    @EventHandler
    public void onEntityMove(EntityMoveEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOWEST)
    public void onServerCommand(ServerCommandEvent event) {
        if (plugin.isServerPaused() && event.getSender() instanceof BlockCommandSender) event.setCancelled(true);
    }
    @EventHandler
    public void onRedstone(BlockRedstoneEvent event) {
        if (plugin.isServerPaused()) event.setNewCurrent(0);
    }
    @EventHandler
    public void onBlockPhysics(BlockPhysicsEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onBlockBurn(BlockBurnEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onBlockSpread(BlockSpreadEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onBlockFade(BlockFadeEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onBlockGrow(BlockGrowEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onBlockForm(BlockFormEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onBlockFromTo(BlockFromToEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(event.getPlayer().getName())) event.setCancelled(true);
    }
    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (plugin.isServerPaused() && !plugin.isRepairPlayer(event.getPlayer().getName())) event.setCancelled(true);
    }
    @EventHandler
    public void onSpawn(CreatureSpawnEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onExplode(EntityExplodeEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }
    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (plugin.isServerPaused()) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onProtectedDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        if (!plugin.isProtectedPlayer(victim.getName())) return;
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            Entity damager = byEntity.getDamager();
            if (damager instanceof Player p && p.getName().equals(victim.getName())) return;
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onProtectedTarget(EntityTargetEvent event) {
        if (event.getTarget() instanceof Player victim && plugin.isProtectedPlayer(victim.getName())) {
            if (event.getEntity() instanceof Player) return;
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onProtectedInteract(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof Player victim && plugin.isProtectedPlayer(victim.getName())) {
            if (event.getPlayer().getName().equals(victim.getName())) return;
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onProtectedServerCommand(ServerCommandEvent event) {
        if (event.getSender() instanceof ConsoleCommandSender) return;
        String message = event.getCommand();
        if (message.startsWith("/")) message = message.substring(1);
        String[] tokens = message.trim().split("\\s+");
        if (isProtectedCommandTarget(tokens)) {
            event.setCancelled(true);
        }
    }

    private boolean isProtectedCommandTarget(String[] tokens) {
        if (tokens.length < 2) return false;
        List<String> protectedList = plugin.getConfig().getStringList("protected-players");
        if (protectedList.isEmpty()) return false;
        for (int i = 1; i < tokens.length; i++) {
            if (protectedList.contains(tokens[i])) return true;
        }
        return false;
    }
}