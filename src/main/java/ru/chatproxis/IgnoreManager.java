package ru.chatproxis;
import org.bukkit.configuration.file.YamlConfiguration;import org.bukkit.entity.Player;import java.io.File;import java.io.IOException;import java.util.*;
public final class IgnoreManager{
 private final ChatProxisPlugin plugin;private final File file;private final Map<UUID,Set<UUID>> ignored=new HashMap<>();
 public IgnoreManager(ChatProxisPlugin p){plugin=p;file=new File(p.getDataFolder(),"ignores.yml");load();}
 public void load(){ignored.clear();YamlConfiguration y=YamlConfiguration.loadConfiguration(file);for(String key:y.getKeys(false))try{UUID owner=UUID.fromString(key);Set<UUID> set=new HashSet<>();for(String value:y.getStringList(key))try{set.add(UUID.fromString(value));}catch(IllegalArgumentException ignoredId){}ignored.put(owner,set);}catch(IllegalArgumentException ex){plugin.getLogger().warning("Invalid UUID in ignores.yml: "+key);}}
 public boolean isIgnoring(Player owner,Player other){return ignored.getOrDefault(owner.getUniqueId(),Set.of()).contains(other.getUniqueId());}
 public boolean toggle(Player owner,Player other){Set<UUID> set=ignored.computeIfAbsent(owner.getUniqueId(),k->new HashSet<>());boolean now;if(set.remove(other.getUniqueId()))now=false;else{set.add(other.getUniqueId());now=true;}save();return now;}
 public Set<UUID> list(Player p){return Set.copyOf(ignored.getOrDefault(p.getUniqueId(),Set.of()));}
 public void save(){YamlConfiguration y=new YamlConfiguration();ignored.forEach((id,set)->y.set(id.toString(),set.stream().map(UUID::toString).toList()));try{if(!plugin.getDataFolder().exists())plugin.getDataFolder().mkdirs();y.save(file);}catch(IOException ex){plugin.getLogger().severe("Cannot save ignores.yml: "+ex.getMessage());}}
}