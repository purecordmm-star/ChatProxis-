package ru.chatproxis;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerDataManager {
    private final ChatProxisPlugin plugin;
    private final File file;
    private final Map<UUID, ChatMode> modes = new HashMap<>();
    private YamlConfiguration yaml;

    public PlayerDataManager(ChatProxisPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
        load();
    }
    public void load() {
        yaml = YamlConfiguration.loadConfiguration(file);
        modes.clear();
        for (String key : yaml.getKeys(false)) {
            try { modes.put(UUID.fromString(key), ChatMode.parse(yaml.getString(key), plugin.getDefaultMode())); }
            catch (IllegalArgumentException ex) { plugin.getLogger().warning("Некорректный UUID в players.yml: " + key); }
        }
    }
    public ChatMode getMode(Player player) { return modes.getOrDefault(player.getUniqueId(), plugin.getDefaultMode()); }
    public void setMode(Player player, ChatMode mode) {
        UUID id = player.getUniqueId();
        modes.put(id, mode);
        yaml.set(id.toString(), mode.name().toLowerCase(java.util.Locale.ROOT));
        save();
    }
    public void save() {
        try {
            if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
            yaml.save(file);
        } catch (IOException ex) { plugin.getLogger().severe("Не удалось сохранить players.yml: " + ex.getMessage()); }
    }
}