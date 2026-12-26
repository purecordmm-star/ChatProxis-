package ru.chatproxis;
import org.bukkit.configuration.file.YamlConfiguration;import org.bukkit.entity.Player;import java.io.File;import java.io.IOException;import java.util.*;
public final class PrefixManager {
 private final ChatProxisPlugin plugin;private final File file;private final Map<UUID,String> values=new HashMap<>();
 public PrefixManager(ChatProxisPlugin p){plugin=p;file=new File(p.getDataFolder(),"prefixes.yml");load();}
 public void load(){values.clear();YamlConfiguration y=YamlConfiguration.loadConfiguration(file);for(String k:y.getKeys(false))try{values.put(UUID.fromString(k),y.getString(k,""));}catch(IllegalArgumentException ex){plugin.getLogger().warning("Invalid UUID in prefixes.yml: "+k);}}
 public String get(Player p){return values.getOrDefault(p.getUniqueId(),"");}
 public void set(Player p,String value){if(value==null||value.isBlank())values.remove(p.getUniqueId());else values.put(p.getUniqueId(),value);save();plugin.getNametagManager().refreshAll();}
 public void save(){YamlConfiguration y=new YamlConfiguration();values.forEach((id,v)->y.set(id.toString(),v));try{if(!plugin.getDataFolder().exists())plugin.getDataFolder().mkdirs();y.save(file);}catch(IOException ex){plugin.getLogger().severe("Cannot save prefixes.yml: "+ex.getMessage());}}
}