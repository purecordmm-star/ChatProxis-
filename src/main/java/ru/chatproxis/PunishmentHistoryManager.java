package ru.chatproxis;
import org.bukkit.configuration.file.YamlConfiguration;import org.bukkit.entity.Player;import java.io.File;import java.io.IOException;import java.time.Instant;import java.time.ZoneId;import java.time.format.DateTimeFormatter;import java.util.*;
public final class PunishmentHistoryManager{
 private final ChatProxisPlugin plugin;private final File file;private final List<String> entries=new ArrayList<>();private static final int LIMIT=500;
 public PunishmentHistoryManager(ChatProxisPlugin p){plugin=p;file=new File(p.getDataFolder(),"punishments.yml");load();}
 public void load(){entries.clear();YamlConfiguration y=YamlConfiguration.loadConfiguration(file);entries.addAll(y.getStringList("history"));while(entries.size()>LIMIT)entries.remove(0);}
 public void add(String action,Player target,String staff,String reason){entries.add(Instant.now().toEpochMilli()+"|"+action+"|"+target.getUniqueId()+"|"+target.getName()+"|"+staff+"|"+reason.replace("|","/"));while(entries.size()>LIMIT)entries.remove(0);save();}
 public List<String> forPlayer(String name,int limit){List<String> out=new ArrayList<>();for(String line:entries){String[] a=line.split("\\|",6);if(a.length>=6&&a[3].equalsIgnoreCase(name))out.add(format(a));}return List.copyOf(out.subList(Math.max(0,out.size()-Math.max(1,Math.min(50,limit))),out.size()));}
 private String format(String[] a){try{String time=DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(Long.parseLong(a[0])));return time+" "+a[1]+" "+a[3]+" by "+a[4]+": "+a[5];}catch(Exception ex){return String.join(" | ",a);}}
 public void save(){YamlConfiguration y=new YamlConfiguration();y.set("history",entries);try{if(!plugin.getDataFolder().exists())plugin.getDataFolder().mkdirs();y.save(file);}catch(IOException ex){plugin.getLogger().severe("Cannot save punishments.yml: "+ex.getMessage());}}
}