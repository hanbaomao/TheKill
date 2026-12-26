package com.thekill;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class MuteCommand implements CommandExecutor, TabCompleter {
    private final TheKillPlugin plugin;

    public MuteCommand(TheKillPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();
        String act;
        switch (cmd) {
            case "mute": act = "mute"; break;
            case "unmute": act = "unmute"; break;
            case "mtoggle": act = "toggle"; break;
            default: return true;
        }

        String[] newArgs = new String[2 + args.length];
        newArgs[0] = "speak";
        newArgs[1] = act;
        System.arraycopy(args, 0, newArgs, 2, args.length);

        if (plugin.getCommand("thekill") != null && plugin.getCommand("thekill").getExecutor() != null) {
            plugin.getCommand("thekill").getExecutor().onCommand(sender, plugin.getCommand("thekill"), "thekill", newArgs);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> completions = new ArrayList<>(Arrays.asList("@a", "@p", "@r", "@s"));
            for (Player p : Bukkit.getOnlinePlayers()) completions.add(p.getName());
            List<String> result = new ArrayList<>();
            StringUtil.copyPartialMatches(args[0], completions, result);
            return result;
        }
        return Collections.emptyList();
    }
}