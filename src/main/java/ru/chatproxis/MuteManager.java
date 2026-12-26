package ru.chatproxis;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MuteManager {
    private static final Pattern DURATION = Pattern.compile("(?i)^(\\d+)(m|h|d)$");
    private static final long MAX_SECONDS = 365L * 86400L;
    private final ChatProxisPlugin plugin;
    private final File file;
    private final Map<UUID, Mute> mutes = new HashMap<>();
    private record Mute(String name, long expiresAt, String reason, String staff) {
        boolean expired() { return expiresAt != -1 && System.currentTimeMillis() >= expiresAt; }
    }
    public MuteManager(ChatProxisPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "mutes.yml");
        load();
    }
    public void load() {
        mutes.clear();
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("mutes");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                ConfigurationSection entry = section.getConfigurationSection(key);
                if (entry == null) continue;
                Mute mute = new Mute(entry.getString("name", "Unknown"), entry.getLong("expires-at", -1),
                        entry.getString("reason", "Не указана"), entry.getString("staff", "Console"));
                if (!mute.expired()) mutes.put(uuid, mute);
            } catch (IllegalArgumentException ex) { plugin.getLogger().warning("Некорректная запись мута: " + key); }
        }
        save();
    }
    public boolean isMuted(Player player) {
        Mute mute = mutes.get(player.getUniqueId());
        if (mute == null) return false;
        if (!mute.expired()) return true;
        mutes.remove(player.getUniqueId());
        save();
        return false;
    }
    public String mute(Player player, String duration, String reason, String staff) {
        long expiry;
        if (duration.equalsIgnoreCase("forever")) expiry = -1;
        else {
            Matcher matcher = DURATION.matcher(duration);
            if (!matcher.matches()) return null;
            try {
                long amount = Long.parseLong(matcher.group(1));
                long factor = switch (matcher.group(2).toLowerCase(java.util.Locale.ROOT)) {
                    case "m" -> 60L; case "h" -> 3600L; case "d" -> 86400L; default -> 0L;
                };
                long seconds = Math.multiplyExact(amount, factor);
                if (seconds < 1 || seconds > MAX_SECONDS) return null;
                expiry = Math.addExact(System.currentTimeMillis(), Math.multiplyExact(seconds, 1000L));
            } catch (ArithmeticException ex) { return null; }
        }
        mutes.put(player.getUniqueId(), new Mute(player.getName(), expiry, reason, staff));
        save();
        return expiry == -1 ? "навсегда" : duration;
    }
    public boolean unmute(Player player) {
        if (mutes.remove(player.getUniqueId()) == null) return false;
        save(); return true;
    }
    public String describe(Player player) {
        Mute mute = mutes.get(player.getUniqueId());
        if (mute == null || mute.expired()) return null;
        String time = mute.expiresAt() == -1 ? "навсегда" : java.time.Instant.ofEpochMilli(mute.expiresAt()).toString();
        return "Срок: " + time + "; причина: " + mute.reason() + "; выдал: " + mute.staff();
    }
    public java.util.List<String> list() {
        java.util.List<String> result = new java.util.ArrayList<>();
        for (var entry : mutes.entrySet()) {
            Mute mute = entry.getValue();
            if (!mute.expired()) result.add(mute.name() + " — " + (mute.expiresAt() == -1 ? "навсегда" : java.time.Instant.ofEpochMilli(mute.expiresAt()).toString()));
        }
        return java.util.List.copyOf(result);
    }
    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (var entry : mutes.entrySet()) {
            String path = "mutes." + entry.getKey();
            Mute mute = entry.getValue();
            yaml.set(path + ".name", mute.name());
            yaml.set(path + ".expires-at", mute.expiresAt());
            yaml.set(path + ".reason", mute.reason());
            yaml.set(path + ".staff", mute.staff());
        }
        try {
            if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
            yaml.save(file);
        } catch (IOException ex) { plugin.getLogger().severe("Не удалось сохранить mutes.yml: " + ex.getMessage()); }
    }
}