package ru.chatproxis;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.scheduler.BukkitTask;

public final class NametagManager {
    private final ChatProxisPlugin plugin;
    private final MiniMessage mini = MiniMessage.miniMessage();
    private BukkitTask pingTask;

    public NametagManager(ChatProxisPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        refreshAll();
        if (pingTask != null) pingTask.cancel();
        pingTask = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshAll, 40L, 40L);
    }

    public void refreshAll() {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            Scoreboard board = viewer.getScoreboard();
            for (Player target : Bukkit.getOnlinePlayers()) {
                apply(board, target);
            }
        }
    }

    public void refresh(Player ignored) {
        refreshAll();
    }

    private void apply(Scoreboard board, Player player) {
        String id = "cpx_" + player.getUniqueId().toString().replace("-", "").substring(0, 12);
        Team team = board.getTeam(id);
        if (team == null) team = board.registerNewTeam(id);

        Team previous = board.getEntryTeam(player.getName());
        if (previous != null && !previous.equals(team)) previous.removeEntry(player.getName());
        if (!team.hasEntry(player.getName())) team.addEntry(player.getName());

        boolean enabled = plugin.isNametagEnabled();
        String prefix = enabled ? plugin.getPrefixManager().get(player) : "";
        String prefixPart = prefix == null || prefix.isBlank() ? "" : prefix + " ";
        team.prefix(enabled ? mini.deserialize(prefixPart) : net.kyori.adventure.text.Component.empty());

        int ping = Math.max(0, player.getPing());
        int good = plugin.getConfig().getInt("ping.good-max", 80);
        int medium = plugin.getConfig().getInt("ping.medium-max", 150);
        String pingText = ping <= good
                ? "<green>" + ping + "ms</green>"
                : ping <= medium ? "<yellow>" + ping + "ms</yellow>" : "<red>" + ping + "ms</red>";
        team.suffix(enabled ? mini.deserialize(" <dark_gray>|</dark_gray> " + pingText)
                : net.kyori.adventure.text.Component.empty());
        team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.ALWAYS);
    }

    public void cleanup(Player player) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            Scoreboard board = viewer.getScoreboard();
            String id = "cpx_" + player.getUniqueId().toString().replace("-", "").substring(0, 12);
            Team team = board.getTeam(id);
            if (team != null) {
                team.removeEntry(player.getName());
                if (team.getEntries().isEmpty()) team.unregister();
            }
        }
    }

    public void shutdown() {
        if (pingTask != null) {
            pingTask.cancel();
            pingTask = null;
        }
        for (Player player : Bukkit.getOnlinePlayers()) cleanup(player);
    }
}
