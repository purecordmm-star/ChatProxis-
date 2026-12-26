package ru.chatproxis.addon;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Team;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

public final class ChatProxisAddon extends JavaPlugin implements Listener, org.bukkit.command.CommandExecutor {
 private static final MiniMessage MM=MiniMessage.miniMessage();
 private static final PlainTextComponentSerializer PLAIN=PlainTextComponentSerializer.plainText();
 private final Map<UUID,String> prefixes=new HashMap<>();
 private final Map<UUID,Boolean> mentions=new HashMap<>(), messages=new HashMap<>();
 private final Map<UUID,Set<UUID>> ignores=new HashMap<>();
 private File file; private Scoreboard board; private int refreshTask,saveTask;

 @Override public void onEnable(){
  if(Bukkit.getPluginManager().getPlugin("ChatProxis3.0")==null){getLogger().severe("ChatProxis3.0 not found; disabling addon.");Bukkit.getPluginManager().disablePlugin(this);return;}
  saveDefaultConfig();file=new File(getDataFolder(),"players.yml");loadData();board=Bukkit.getScoreboardManager().getMainScoreboard();
  Bukkit.getPluginManager().registerEvents(this,this);
  for(String command : List.of("cpa","prefix","mention","msgtoggle","ignore","unignore")){ if(getCommand(command)!=null)getCommand(command).setExecutor(this); }
  int period=Math.max(20,getConfig().getInt("nametag.update-ticks",40));
  refreshTask=Bukkit.getScheduler().scheduleSyncRepeatingTask(this,this::refreshAll,1L,period);
  int savePeriod=Math.max(10,getConfig().getInt("storage.save-interval-seconds",60))*20;
  saveTask=Bukkit.getScheduler().scheduleSyncRepeatingTask(this,this::saveData,savePeriod,savePeriod);
  getLogger().info("ChatProxisAddon 1.0.0 enabled.");
 }
 @Override public void onDisable(){if(refreshTask!=0)Bukkit.getScheduler().cancelTask(refreshTask);if(saveTask!=0)Bukkit.getScheduler().cancelTask(saveTask);for(Player p:Bukkit.getOnlinePlayers())removeTeam(p);saveData();}

 private void loadData(){
  prefixes.clear();mentions.clear();messages.clear();ignores.clear();
  YamlConfiguration y=YamlConfiguration.loadConfiguration(file);
  if(y.getConfigurationSection("players")==null)return;
  for(String key:y.getConfigurationSection("players").getKeys(false))try{
   UUID id=UUID.fromString(key);String root="players."+key;
   prefixes.put(id,y.getString(root+".prefix",""));mentions.put(id,y.getBoolean(root+".mentions",true));messages.put(id,y.getBoolean(root+".messages",true));
   Set<UUID> set=new HashSet<>();for(String raw:y.getStringList(root+".ignored"))try{set.add(UUID.fromString(raw));}catch(IllegalArgumentException ignored){}
   ignores.put(id,set);
  }catch(IllegalArgumentException ex){getLogger().warning("Invalid player UUID: "+key);}
 }
 private void saveData(){
  if(file==null)return;YamlConfiguration y=new YamlConfiguration();Set<UUID> ids=new HashSet<>();
  ids.addAll(prefixes.keySet());ids.addAll(mentions.keySet());ids.addAll(messages.keySet());ids.addAll(ignores.keySet());
  for(UUID id:ids){String r="players."+id;y.set(r+".prefix",prefixes.getOrDefault(id,""));y.set(r+".mentions",mentions.getOrDefault(id,true));y.set(r+".messages",messages.getOrDefault(id,true));y.set(r+".ignored",ignores.getOrDefault(id,Set.of()).stream().map(UUID::toString).toList());}
  try{if(!getDataFolder().exists())getDataFolder().mkdirs();y.save(file);}catch(IOException e){getLogger().severe("Cannot save players.yml: "+e.getMessage());}
 }

 // ChatProxis3.0 cancels AsyncChatEvent and strips components to plain text.
 // Therefore this addon can notify mentions, but cannot style the original chat output without an API.
 @EventHandler(priority=EventPriority.LOWEST) public void onChat(AsyncChatEvent e){
  String text=PLAIN.serialize(e.message());UUID sender=e.getPlayer().getUniqueId();
  Bukkit.getScheduler().runTask(this,()->notifyMentions(sender,text));
 }
 private void notifyMentions(UUID senderId,String text){
  Player sender=Bukkit.getPlayer(senderId);if(sender==null)return;
  List<Player> online=new ArrayList<>(Bukkit.getOnlinePlayers());
  online.removeIf(p->p.getUniqueId().equals(senderId)||!sender.canSee(p));
  online.sort(Comparator.comparingInt((Player p)->p.getName().length()).reversed());
  if(online.isEmpty())return;
  String names=online.stream().map(p->Pattern.quote(p.getName())).collect(Collectors.joining("|"));
  Matcher m=Pattern.compile("(?<![A-Za-z0-9_])@?("+names+")(?![A-Za-z0-9_])",Pattern.CASE_INSENSITIVE).matcher(text);
  Set<UUID> done=new HashSet<>();
  while(m.find())for(Player target:online)if(target.getName().equalsIgnoreCase(m.group(1))&&done.add(target.getUniqueId())
    &&messages.getOrDefault(target.getUniqueId(),true)&&mentions.getOrDefault(target.getUniqueId(),true)){
   send(target,"messages.mention-notification","{player}",sender.getName());
   target.playSound(target.getLocation(),Sound.ENTITY_EXPERIENCE_ORB_PICKUP,.35f,1.35f);
  }
 }

 @EventHandler(priority=EventPriority.HIGHEST) public void onJoin(PlayerJoinEvent e){
  e.joinMessage(null);Bukkit.getScheduler().runTask(this,this::refreshAll);
  String key=e.getPlayer().hasPlayedBefore()?"join-message":"first-join-message";broadcast(key,e.getPlayer().getName());
 }
 @EventHandler(priority=EventPriority.HIGHEST) public void onQuit(PlayerQuitEvent e){
  e.quitMessage(null);broadcast("quit-message",e.getPlayer().getName());removeTeam(e.getPlayer());
 }
 @EventHandler(priority=EventPriority.LOWEST,ignoreCancelled=true) public void onPmCommand(PlayerCommandPreprocessEvent e){
  String[] a=e.getMessage().substring(1).split("\\s+",3);if(a.length<2||!Set.of("msg","tell","w").contains(a[0].toLowerCase(Locale.ROOT)))return;
  Player target=Bukkit.getPlayerExact(a[1]);if(target==null)return;
  if(!messages.getOrDefault(target.getUniqueId(),true)){e.setCancelled(true);send(e.getPlayer(),"messages.pm-disabled");}
  else if(ignores.getOrDefault(target.getUniqueId(),Set.of()).contains(e.getPlayer().getUniqueId())){e.setCancelled(true);send(e.getPlayer(),"messages.pm-ignored");}
 }

 private void refreshAll(){for(Player p:Bukkit.getOnlinePlayers())refresh(p);}
 private void refresh(Player p){
  String id=p.getUniqueId().toString().replace("-","").substring(0,12),name="cpa_"+id;
  Team t=board.getTeam(name);if(t==null)t=board.registerNewTeam(name);if(!t.hasEntry(p.getName()))t.addEntry(p.getName());
  if(!getConfig().getBoolean("nametag.enabled",true)){t.prefix(Component.empty());t.suffix(Component.empty());return;}
  String raw=prefixes.getOrDefault(p.getUniqueId(),"");
  Component prefix=raw.isBlank()?Component.empty():MM.deserialize(raw);
  String pf=getConfig().getString("nametag.format-prefix","<gray>[</gray>{prefix}<gray>]</gray> <dark_gray>|</dark_gray> ");
  t.prefix(MM.deserialize(pf.replace("{prefix}",MM.serialize(prefix))));
  int ping=Math.max(0,p.getPing()),good=getConfig().getInt("nametag.good-ping-max",80),mid=getConfig().getInt("nametag.medium-ping-max",150);
  String color=ping<=good?"green":ping<=mid?"yellow":"red";
  Component pingText=MM.deserialize("<"+color+">"+ping+"ms</"+color+">");
  String sf=getConfig().getString("nametag.format-suffix"," <dark_gray>|</dark_gray> {ping}");
  t.suffix(MM.deserialize(sf.replace("{ping}",MM.serialize(pingText))));
 }
 private void removeTeam(Player p){if(board==null)return;String n="cpa_"+p.getUniqueId().toString().replace("-","").substring(0,12);Team t=board.getTeam(n);if(t!=null)t.unregister();}
 private void broadcast(String path,String player){String raw=getConfig().getString(path,"");if(raw!=null&&!raw.isBlank())Bukkit.broadcast(MM.deserialize(raw.replace("{player}",MM.escapeTags(player))));}
 private void send(Player p,String path){send(p,path,"","");}
 private void send(Player p,String path,String key,String value){String raw=getConfig().getString(path,"<red>Missing message: "+path);if(!key.isEmpty())raw=raw.replace(key,MM.escapeTags(value));p.sendMessage(MM.deserialize(raw));}
 private void usage(org.bukkit.command.CommandSender s,String value){s.sendMessage(MM.deserialize(getConfig().getString("messages.usage").replace("{usage}",MM.escapeTags(value))));}

 @Override public boolean onCommand(org.bukkit.command.CommandSender s,org.bukkit.command.Command c,String label,String[] a){
  String cmd=c.getName().toLowerCase(Locale.ROOT);
  if(cmd.equals("cpa")){
   if(!s.hasPermission("chatproxisaddon.admin")){s.sendMessage(MM.deserialize(getConfig().getString("messages.no-permission")));return true;}
   if(a.length==1&&a[0].equalsIgnoreCase("reload")){reloadConfig();loadData();refreshAll();s.sendMessage(MM.deserialize(getConfig().getString("messages.reloaded")));return true;}
   if(a.length==1&&a[0].equalsIgnoreCase("nametag")){boolean on=!getConfig().getBoolean("nametag.enabled",true);getConfig().set("nametag.enabled",on);saveConfig();refreshAll();s.sendMessage(MM.deserialize(getConfig().getString(on?"messages.nametag-on":"messages.nametag-off")));return true;}
   s.sendMessage(MM.deserialize("<gray>/cpa reload</gray> — reload; <gray>/cpa nametag</gray> — toggle nametags"));return true;
  }
  if(cmd.equals("prefix")){
   if(!s.hasPermission("chatproxisaddon.prefix")){s.sendMessage(MM.deserialize(getConfig().getString("messages.no-permission")));return true;}
   if(a.length<2){usage(s,"/prefix <set|clear> <игрок> [MiniMessage]");return true;}
   Player target=Bukkit.getPlayerExact(a[1]);if(target==null){s.sendMessage(MM.deserialize(getConfig().getString("messages.unknown-player")));return true;}
   if(a[0].equalsIgnoreCase("clear")){prefixes.remove(target.getUniqueId());saveData();refreshAll();s.sendMessage(MM.deserialize(getConfig().getString("messages.prefix-clear").replace("{player}",MM.escapeTags(target.getName()))));return true;}
   if(!a[0].equalsIgnoreCase("set")||a.length<3){usage(s,"/prefix set <игрок> <MiniMessage-префикс>");return true;}
   String value=String.join(" ",Arrays.copyOfRange(a,2,a.length));if(value.length()>128){s.sendMessage(MM.deserialize("<red>Prefix is too long."));return true;}
   try{MM.deserialize(value);}catch(Exception ex){s.sendMessage(MM.deserialize("<red>Invalid MiniMessage."));return true;}
   prefixes.put(target.getUniqueId(),value);saveData();refreshAll();s.sendMessage(MM.deserialize(getConfig().getString("messages.prefix-set").replace("{player}",MM.escapeTags(target.getName()))));return true;
  }
  if(!(s instanceof Player p)){s.sendMessage(MM.deserialize(getConfig().getString("messages.player-only")));return true;}
  if(cmd.equals("mention")){boolean on=!mentions.getOrDefault(p.getUniqueId(),true);mentions.put(p.getUniqueId(),on);saveData();send(p,on?"messages.mention-on":"messages.mention-off");return true;}
  if(cmd.equals("msgtoggle")){boolean on=!messages.getOrDefault(p.getUniqueId(),true);messages.put(p.getUniqueId(),on);saveData();send(p,on?"messages.msgtoggle-on":"messages.msgtoggle-off");return true;}
  if(cmd.equals("ignore")||cmd.equals("unignore")){
   if(a.length!=1){usage(s,cmd.equals("ignore")?"/ignore <ник|list>":"/unignore <ник>");return true;}
   if(cmd.equals("ignore")&&a[0].equalsIgnoreCase("list")){Set<UUID> set=ignores.getOrDefault(p.getUniqueId(),Set.of());if(set.isEmpty())send(p,"messages.ignored-list-empty");else p.sendMessage(MM.deserialize("<yellow>Игнорируются: <white>"+MM.escapeTags(set.stream().map(id->{OfflinePlayer op=Bukkit.getOfflinePlayer(id);return op.getName()==null?id.toString():op.getName();}).collect(Collectors.joining(", ")))));return true;}
   Player target=Bukkit.getPlayerExact(a[0]);if(target==null||target.equals(p)){send(p,"messages.unknown-player");return true;}
   Set<UUID> set=ignores.computeIfAbsent(p.getUniqueId(),k->new HashSet<>());
   if(cmd.equals("ignore")&&set.add(target.getUniqueId()))send(p,"messages.ignored","{player}",target.getName());
   else{set.remove(target.getUniqueId());send(p,"messages.unignored","{player}",target.getName());}
   saveData();return true;
  }
  return false;
 }
}
