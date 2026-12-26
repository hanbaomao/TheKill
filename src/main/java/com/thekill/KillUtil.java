package com.thekill;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public class KillUtil {
    public static final NamespacedKey KILL_SWORD_KEY = new NamespacedKey(TheKillPlugin.getInstance(), "kill_sword");
    public static final NamespacedKey KICKBAN_SWORD_KEY = new NamespacedKey(TheKillPlugin.getInstance(), "kickban_sword");

    private static ItemStack createSword(Material mat, String nameKey, String loreKey, NamespacedKey pdcKey) {
        ItemStack sword = new ItemStack(mat);
        ItemMeta meta = sword.getItemMeta();
        if (meta != null) {
            meta.displayName(TextUtil.parse(TheKillPlugin.getInstance().getMessages().getString(nameKey)));
            meta.setUnbreakable(true);
            
            List<String> loreStr = TheKillPlugin.getInstance().getMessages().getStringList(loreKey);
            List<Component> lore = new ArrayList<>();
            for (String s : loreStr) lore.add(TextUtil.parse(s));
            meta.lore(lore);
            
            meta.getPersistentDataContainer().set(pdcKey, PersistentDataType.BYTE, (byte) 1);
            sword.setItemMeta(meta);
        }
        return sword;
    }

    public static ItemStack createKillSword() {
        return createSword(Material.NETHERITE_SWORD, "sword-kill-name", "sword-kill-lore", KILL_SWORD_KEY);
    }
    public static boolean isKillSword(ItemStack item) {
        return item != null && item.getItemMeta() != null && item.getItemMeta().getPersistentDataContainer().has(KILL_SWORD_KEY, PersistentDataType.BYTE);
    }

    public static ItemStack createKickBanSword() {
        return createSword(Material.DIAMOND_SWORD, "sword-kickban-name", "sword-kickban-lore", KICKBAN_SWORD_KEY);
    }
    public static boolean isKickBanSword(ItemStack item) {
        return item != null && item.getItemMeta() != null && item.getItemMeta().getPersistentDataContainer().has(KICKBAN_SWORD_KEY, PersistentDataType.BYTE);
    }
}