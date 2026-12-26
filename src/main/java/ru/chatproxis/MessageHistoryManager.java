package ru.chatproxis;
import org.bukkit.configuration.file.YamlConfiguration;import org.bukkit.entity.Player;import java.io.File;import java.io.IOException;import java.time.Instant;import java.time.ZoneId;import java.time.format.DateTimeFormatter;import java.util.*;
public final class MessageHistoryManager{
 private static final int LIMIT=50;private final ChatProxisPlugin plugin;private final File file;private final Map<UUID,List<String>> history=new HashMap<>();
 public MessageHistoryManager(ChatProxisPlugin p){plugin=p;file=new File(p.getDataFolder(),"private-history.yml");load();}
 public void load(){history.clear();YamlConfiguration y=YamlConfiguration.loadConfiguration(file);for(String k:y.getKeys(false))try{history.put(UUID.fromString(k),new ArrayList<>(y.getStringList(k)));}catch(IllegalArgumentException ex){plugin.getLogger().warning("Invalid UUID in private-history.yml: "+k);}}
 public void add(Player from,Player to,String message){String line=Instant.now().toEpochMilli()+"|"+from.getName()+"|"+to.getName()+"|"+message.replace("\n"," ");addLine(from.getUniqueId(),line);addLine(to.getUniqueId(),line);save();}
 private void addLine(UUID id,String line){List<String> list=history.computeIfAbsent(id,k->new ArrayList<>());list.add(line);while(list.size()>LIMIT)list.remove(0);}
 public List<String> get(Player p,int amount){List<String> all=history.getOrDefault(p.getUniqueId(),List.of());int start=Math.max(0,all.size()-Math.max(1,Math.min(amount,50)));return List.copyOf(all.subList(start,all.size()));}
 public String format(String line){String[] a=line.split("\\|",4);if(a.length<4)return line;try{String time=DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(Long.parseLong(a[0])));return "["+time+"] "+a[1]+" -> "+a[2]+": "+a[3];}catch(Exception ex){return line;}}
 public void save(){YamlConfiguration y=new YamlConfiguration();history.forEach((id,list)->y.set(id.toString(),list));try{if(!plugin.getDataFolder().exists())plugin.getDataFolder().mkdirs();y.save(file);}catch(IOException ex){plugin.getLogger().severe("Cannot save private-history.yml: "+ex.getMessage());}}
}