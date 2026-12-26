package ru.chatproxis;
import org.bukkit.configuration.file.YamlConfiguration;import org.bukkit.entity.Player;import java.io.File;import java.io.IOException;import java.util.*;
public final class PlayerSettingsManager {
 private final ChatProxisPlugin plugin;private final File file;private final Map<UUID,Boolean> msg=new HashMap<>(),mentions=new HashMap<>();
 public PlayerSettingsManager(ChatProxisPlugin p){plugin=p;file=new File(p.getDataFolder(),"player-settings.yml");load();}
 public void load(){msg.clear();mentions.clear();YamlConfiguration y=YamlConfiguration.loadConfiguration(file);for(String k:y.getKeys(false))try{UUID id=UUID.fromString(k);msg.put(id,y.getBoolean(k+".msg-enabled",true));mentions.put(id,y.getBoolean(k+".mention-enabled",true));}catch(IllegalArgumentException ex){plugin.getLogger().warning("Invalid UUID in player-settings.yml: "+k);}}
 public boolean acceptsMessages(Player p){return msg.getOrDefault(p.getUniqueId(),true);}public boolean acceptsMentions(Player p){return acceptsMessages(p)&&mentions.getOrDefault(p.getUniqueId(),true);}
 public boolean toggleMessages(Player p){UUID id=p.getUniqueId();boolean v=!acceptsMessages(p);msg.put(id,v);save();return v;}public boolean toggleMentions(Player p){UUID id=p.getUniqueId();boolean v=!mentions.getOrDefault(id,true);mentions.put(id,v);save();return v;}
 public void save(){YamlConfiguration y=new YamlConfiguration();Set<UUID> ids=new HashSet<>(msg.keySet());ids.addAll(mentions.keySet());for(UUID id:ids){y.set(id+".msg-enabled",msg.getOrDefault(id,true));y.set(id+".mention-enabled",mentions.getOrDefault(id,true));}try{if(!plugin.getDataFolder().exists())plugin.getDataFolder().mkdirs();y.save(file);}catch(IOException ex){plugin.getLogger().severe("Cannot save player-settings.yml: "+ex.getMessage());}}
}