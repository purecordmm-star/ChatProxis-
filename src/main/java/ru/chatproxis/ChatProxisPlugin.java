package ru.chatproxis;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ChatProxisPlugin extends JavaPlugin implements Listener {
    private final Map<UUID, UUID> replies = new HashMap<>();
    private final MiniMessage mini = MiniMessage.miniMessage();
    private PlayerDataManager playerData;
    private MuteManager muteManager;
    private ChatManager chatManager;
    private ChatMode defaultMode;
    private long cooldownNanos;
    private double radiusSquared;
    private int maxMessageLength;

    @Override public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        playerData = new PlayerDataManager(this);
        muteManager = new MuteManager(this);
        chatManager = new ChatManager(this);
        Bukkit.getPluginManager().registerEvents(chatManager, this);
        Bukkit.getPluginManager().registerEvents(this, this);
        for (String name : new String[]{"chat","local","global","me","msg","reply","mute","unmute"}) {
            PluginCommand cmd = getCommand(name);
            if (cmd == null) getLogger().severe("Команда отсутствует в plugin.yml: " + name);
            else cmd.setExecutor(this);
        }
        getLogger().info("ChatProxis 4.0.0 включён.");
    }
    @Override public void onDisable() {
        if (playerData != null) playerData.save();
        if (muteManager != null) muteManager.save();
    }
    private void loadSettings() {
        reloadConfig();
        cooldownNanos = Math.max(1L, getConfig().getLong("chat-cooldown-millis",700L)) * 1_000_000L;
        double radius = Math.max(0.0, getConfig().getDouble("local-radius",30.0));
        radiusSquared = radius * radius;
        maxMessageLength = Math.max(1,getConfig().getInt("max-message-length",256));
        defaultMode = ChatMode.parse(getConfig().getString("default-chat-mode","local"),ChatMode.LOCAL);
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(java.util.Locale.ROOT);
        switch (name) {
            case "chat" -> {
                if (args.length == 0) {
                    if (sender instanceof Player p) sender.sendMessage(mini.deserialize("<gray>Режим чата: " +
                            (playerData.getMode(p) == ChatMode.LOCAL ? "<aqua>локальный" : "<gold>глобальный") +
                            "</gray><newline><gray>Команды: /chat local, /chat global, /chat reload</gray>"));
                    else sender.sendMessage("Использование: /chat <local|global|reload>");
                    return true;
                }
                String sub = args[0].toLowerCase(java.util.Locale.ROOT);
                if (sub.equals("reload")) {
                    if (!sender.hasPermission("chatproxis.admin")) return noPermission(sender);
                    loadSettings(); playerData.load(); muteManager.load();
                    sendConfigured(sender,"messages.reload"); return true;
                }
                if (!(sender instanceof Player p)) { sendConfigured(sender,"messages.player-only"); return true; }
                ChatMode mode = ChatMode.parse(sub,null);
                if (mode == null) { sender.sendMessage(mini.deserialize("<red>Использование: /chat <local|global|reload>")); return true; }
                playerData.setMode(p,mode);
                sendConfigured(sender,mode == ChatMode.LOCAL ? "messages.mode-local" : "messages.mode-global");
                return true;
            }
            case "local", "global" -> {
                if (!(sender instanceof Player p)) { sendConfigured(sender,"messages.player-only"); return true; }
                if (args.length == 0) { usage(sender,"/"+name+" <сообщение>"); return true; }
                chatManager.send(p,String.join(" ",args),name.equals("local") ? ChatMode.LOCAL : ChatMode.GLOBAL);
                return true;
            }
            case "me" -> {
                if (!(sender instanceof Player p)) { sendConfigured(sender,"messages.player-only"); return true; }
                if (!sender.hasPermission("chatproxis.me")) return noPermission(sender);
                if (args.length == 0) { usage(sender,"/me <действие>"); return true; }
                Bukkit.broadcast(mini.deserialize("<light_purple>* "+mini.escapeTags(p.getName()+" "+String.join(" ",args))+"</light_purple>"));
                return true;
            }
            case "msg" -> {
                if (!(sender instanceof Player p)) { sendConfigured(sender,"messages.player-only"); return true; }
                if (args.length < 2) { usage(sender,"/msg <игрок> <сообщение>"); return true; }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) { sendConfigured(sender,"messages.unknown-player"); return true; }
                if (target.equals(p)) { sender.sendMessage(mini.deserialize("<red>Нельзя отправить сообщение самому себе.")); return true; }
                chatManager.sendPrivate(p,target,String.join(" ",java.util.Arrays.copyOfRange(args,1,args.length)));
                return true;
            }
            case "reply" -> {
                if (!(sender instanceof Player p)) { sendConfigured(sender,"messages.player-only"); return true; }
                if (args.length == 0) { usage(sender,"/reply <сообщение>"); return true; }
                UUID id = replies.get(p.getUniqueId());
                Player target = id == null ? null : Bukkit.getPlayer(id);
                if (target == null) { sendConfigured(sender,"messages.unknown-player"); return true; }
                chatManager.sendPrivate(p,target,String.join(" ",args)); return true;
            }
            case "mute" -> {
                if (!sender.hasPermission("chatproxis.mute")) return noPermission(sender);
                if (args.length < 3) { usage(sender,"/mute <игрок> <1m|1h|1d|forever> <причина>"); return true; }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) { sendConfigured(sender,"messages.unknown-player"); return true; }
                String duration = muteManager.mute(target,args[1],String.join(" ",java.util.Arrays.copyOfRange(args,2,args.length)),sender.getName());
                if (duration == null) { sender.sendMessage(mini.deserialize("<red>Неверная длительность. Максимум 365d.")); return true; }
                sender.sendMessage(mini.deserialize("<green>Игрок "+mini.escapeTags(target.getName())+" получил мут на "+mini.escapeTags(duration)+"."));
                target.sendMessage(mini.deserialize("<red>Вы получили мут на "+mini.escapeTags(duration)+"."));
                return true;
            }
            case "unmute" -> {
                if (!sender.hasPermission("chatproxis.unmute")) return noPermission(sender);
                if (args.length != 1) { usage(sender,"/unmute <игрок>"); return true; }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) { sendConfigured(sender,"messages.unknown-player"); return true; }
                if (!muteManager.unmute(target)) { sender.sendMessage(mini.deserialize("<red>У игрока нет активного мута.")); return true; }
                sender.sendMessage(mini.deserialize("<green>Мут снят с игрока "+mini.escapeTags(target.getName())+"."));
                target.sendMessage(mini.deserialize("<green>Ваш мут снят.")); return true;
            }
            default -> { return false; }
        }
        return true;
    }
    @EventHandler public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        chatManager.cleanup(id); replies.remove(id); replies.values().removeIf(id::equals);
    }
    private boolean noPermission(CommandSender sender) { sendConfigured(sender,"messages.no-permission"); return true; }
    private void usage(CommandSender sender,String value) { sender.sendMessage(mini.deserialize("<red>Использование: "+mini.escapeTags(value))); }
    public void sendConfigured(CommandSender sender,String path) { sender.sendMessage(mini.deserialize(getConfig().getString(path,"<red>Неизвестное сообщение: "+path))); }
    public PlayerDataManager getPlayerData() { return playerData; }
    public MuteManager getMuteManager() { return muteManager; }
    public Map<UUID,UUID> getReplyTargets() { return replies; }
    public ChatMode getDefaultMode() { return defaultMode; }
    public long getCooldownNanos() { return cooldownNanos; }
    public double getRadiusSquared() { return radiusSquared; }
    public int getMaxMessageLength() { return maxMessageLength; }
}