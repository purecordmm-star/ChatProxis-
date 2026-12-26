package ru.chatproxis;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ChatManager implements Listener {
    private final ChatProxisPlugin plugin;
    private final Map<UUID, Long> lastMessage = new ConcurrentHashMap<>();
    private final MiniMessage mini = MiniMessage.miniMessage();
    public ChatManager(ChatProxisPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        event.setCancelled(true);
        Player sender = event.getPlayer();
        String text = PlainTextComponentSerializer.plainText().serialize(event.message());
        Bukkit.getScheduler().runTask(plugin, () -> dispatch(sender, text, null));
    }
    public void send(Player sender, String text, ChatMode mode) { dispatch(sender, text, mode); }

    private void dispatch(Player sender, String raw, ChatMode forcedMode) {
        if (!sender.isOnline()) return;
        if (plugin.getMuteManager().isMuted(sender)) { plugin.sendConfigured(sender, "messages.muted"); return; }
        long now = System.nanoTime();
        long last = lastMessage.getOrDefault(sender.getUniqueId(), 0L);
        if (now - last < plugin.getCooldownNanos()) { plugin.sendConfigured(sender, "messages.cooldown"); return; }
        String text = raw.strip();
        if (text.isEmpty()) return;
        if (text.startsWith("!")) { forcedMode = ChatMode.GLOBAL; text = text.substring(1).stripLeading(); }
        if (text.length() > plugin.getMaxMessageLength()) { plugin.sendConfigured(sender, "messages.too-long"); return; }
        lastMessage.put(sender.getUniqueId(), now);
        ChatMode mode = forcedMode == null ? plugin.getPlayerData().getMode(sender) : forcedMode;
        String key = mode == ChatMode.GLOBAL ? "messages.global-format" : "messages.local-format";
        String format = plugin.getConfig().getString(key, "{player}: {message}");
        Component message = mini.deserialize(format.replace("{player}", mini.escapeTags(sender.getName()))
                .replace("{message}", mini.escapeTags(text)));
        int delivered = 0;
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (mode == ChatMode.GLOBAL || (viewer.getWorld().equals(sender.getWorld())
                    && viewer.getLocation().distanceSquared(sender.getLocation()) <= plugin.getRadiusSquared())) {
                viewer.sendMessage(message);
                delivered++;
            }
        }
        if (mode == ChatMode.LOCAL && delivered == 1) plugin.sendConfigured(sender, "messages.no-recipients");
    }
    public void sendPrivate(Player sender, Player target, String text) {
        if (!sender.isOnline() || !target.isOnline()) return;
        if (plugin.getMuteManager().isMuted(sender)) { plugin.sendConfigured(sender, "messages.muted"); return; }
        if (text.isBlank() || text.length() > plugin.getMaxMessageLength()) {
            plugin.sendConfigured(sender, "messages.too-long"); return;
        }
        String format = plugin.getConfig().getString("messages.private-format", "<light_purple>[ЛС] {from} -> {to}: {message}");
        Component component = mini.deserialize(format.replace("{from}", mini.escapeTags(sender.getName()))
                .replace("{to}", mini.escapeTags(target.getName())).replace("{message}", mini.escapeTags(text)));
        sender.sendMessage(component);
        target.sendMessage(component);
        plugin.getReplyTargets().put(sender.getUniqueId(), target.getUniqueId());
        plugin.getReplyTargets().put(target.getUniqueId(), sender.getUniqueId());
    }
    public void cleanup(UUID uuid) { lastMessage.remove(uuid); }
}