package com.leugim.tagsanimadas;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class TagsAnimadas extends JavaPlugin implements Listener {
    private final List<Tag> tags = new ArrayList<Tag>();
    private BukkitTask animation;
    private long frame;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        loadTags();
    }

    @Override
    public void onDisable() {
        if (animation != null) {
            animation.cancel();
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            removeTeam(player.getUniqueId());
        }
    }

    private void loadTags() {
        if (animation != null) {
            animation.cancel();
        }
        tags.clear();
        ConfigurationSection section = getConfig().getConfigurationSection("tags");
        if (section != null) {
            for (String name : section.getKeys(false)) {
                ConfigurationSection entry = section.getConfigurationSection(name);
                if (entry == null) {
                    continue;
                }
                List<String> frames = entry.getStringList("quadros");
                if (frames.isEmpty()) {
                    getLogger().warning("A tag '" + name + "' não possui quadros e será ignorada.");
                    continue;
                }
                tags.add(new Tag(entry.getString("permissao", ""), entry.getInt("prioridade"), frames));
            }
        }
        Collections.sort(tags, new Comparator<Tag>() {
            @Override
            public int compare(Tag first, Tag second) {
                return Integer.compare(second.priority, first.priority);
            }
        });
        frame = 0;
        updateAll();
        long interval = Math.max(1L, getConfig().getLong("intervalo", 10L));
        animation = Bukkit.getScheduler().runTaskTimer(this, new Runnable() {
            @Override
            public void run() {
                frame++;
                updateAll();
            }
        }, interval, interval);
    }

    private void updateAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            updatePlayer(player);
        }
    }

    private void updatePlayer(Player player) {
        Tag selected = null;
        for (Tag tag : tags) {
            if (tag.permission.isEmpty() || player.hasPermission(tag.permission)) {
                selected = tag;
                break;
            }
        }
        if (selected == null) {
            removeTeam(player.getUniqueId());
            return;
        }
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        String teamName = teamName(player.getUniqueId());
        Team team = scoreboard.getTeam(teamName);
        if (team == null) {
            team = scoreboard.registerNewTeam(teamName);
        }
        String prefix = ChatColor.translateAlternateColorCodes('&', selected.frames.get((int) (frame % selected.frames.size())));
        if (prefix.length() > 16) {
            prefix = prefix.substring(0, 16);
        }
        if (prefix.endsWith("§")) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        if (!prefix.equals(team.getPrefix())) {
            team.setPrefix(prefix);
        }
        if (!team.hasEntry(player.getName())) {
            team.addEntry(player.getName());
        }
    }

    private String teamName(UUID uuid) {
        return "kt" + uuid.toString().replace("-", "").substring(0, 14);
    }

    private void removeTeam(UUID uuid) {
        Team team = Bukkit.getScoreboardManager().getMainScoreboard().getTeam(teamName(uuid));
        if (team != null) {
            team.unregister();
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        updatePlayer(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        removeTeam(event.getPlayer().getUniqueId());
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !args[0].equalsIgnoreCase("reload")) {
            sender.sendMessage(ChatColor.RED + "Use /tags reload.");
            return true;
        }
        if (!sender.hasPermission("tags.admin")) {
            sender.sendMessage(ChatColor.RED + "Você não tem permissão para executar este comando.");
            return true;
        }
        reloadConfig();
        loadTags();
        sender.sendMessage(ChatColor.GREEN + "Configuração das tags recarregada.");
        return true;
    }

    private static final class Tag {
        private final String permission;
        private final int priority;
        private final List<String> frames;

        private Tag(String permission, int priority, List<String> frames) {
            this.permission = permission;
            this.priority = priority;
            this.frames = frames;
        }
    }
}