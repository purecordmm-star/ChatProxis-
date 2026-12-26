package ru.chatproxis;

import net.kyori.adventure.text.Component;import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public final class ChatProxisPlugin extends JavaPlugin {
 private final Map<UUID,UUID> replies=new HashMap<>();private final MiniMessage mini=MiniMessage.miniMessage();
 private PlayerDataManager playerData;private MuteManager muteManager;private PlayerSettingsManager playerSettings;private PrefixManager prefixManager;private NametagManager nametagManager;private ChatManager chatManager;private IgnoreManager ignoreManager;private MessageHistoryManager messageHistory;private PunishmentHistoryManager punishmentHistory;private boolean chatLocked;private int slowmodeSeconds;
 private ChatMode defaultMode;private long cooldownNanos;private double radiusSquared;private int maxMessageLength;
 @Override public void onEnable(){
  saveDefaultConfig();loadSettings();playerData=new PlayerDataManager(this);muteManager=new MuteManager(this);playerSettings=new PlayerSettingsManager(this);prefixManager=new PrefixManager(this);
  nametagManager=new NametagManager(this);chatManager=new ChatManager(this);ignoreManager=new IgnoreManager(this);messageHistory=new MessageHistoryManager(this);punishmentHistory=new PunishmentHistoryManager(this);
  Bukkit.getPluginManager().registerEvents(chatManager,this);Bukkit.getPluginManager().registerEvents(new JoinQuitListener(this),this);
  for(String name:new String[]{"chat","local","global","me","msg","reply","mute","unmute","prefix","msgtoggle","mention","ignore","unignore","msghistory","clearchat","mutelist","checkmute","punishhistory"}){
   PluginCommand c=getCommand(name);if(c==null)getLogger().severe("Missing command in plugin.yml: "+name);else c.setExecutor(this);
  }
  nametagManager.start();getLogger().info("ChatProxis 4.0.0 enabled.");
 }
 @Override public void onDisable(){if(nametagManager!=null)nametagManager.shutdown();if(playerData!=null)playerData.save();if(muteManager!=null)muteManager.save();if(playerSettings!=null)playerSettings.save();if(prefixManager!=null)prefixManager.save();if(ignoreManager!=null)ignoreManager.save();if(messageHistory!=null)messageHistory.save();if(punishmentHistory!=null)punishmentHistory.save();}
 private void loadSettings(){
  reloadConfig();cooldownNanos=Math.max(1L,getConfig().getLong("chat-cooldown-millis",700L))*1_000_000L;
  double radius=Math.max(0.0,getConfig().getDouble("local-radius",30.0));radiusSquared=radius*radius;
  maxMessageLength=Math.max(1,getConfig().getInt("max-message-length",256));chatLocked=getConfig().getBoolean("chat-locked",false);slowmodeSeconds=Math.max(0,getConfig().getInt("slowmode-seconds",0));defaultMode=ChatMode.parse(getConfig().getString("default-chat-mode","local"),ChatMode.LOCAL);
 }
 @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
  String name=command.getName().toLowerCase(Locale.ROOT);
  switch(name){
   case "chat"->{
    if(args.length==0){if(sender instanceof Player p)sender.sendMessage(mini.deserialize("<gray>Режим: "+(playerData.getMode(p)==ChatMode.LOCAL?"<aqua>локальный":"<gold>глобальный")+"</gray>"));
     sender.sendMessage(mini.deserialize("<gray>Доступные команды:</gray><newline><white>/chat local</white> — локальный режим<newline><white>/chat global</white> — глобальный режим<newline><white>/chat nametag</white> — переключить Prefix/Ping над игроками (OP)<newline><white>/chat lock|unlock</white> — закрыть/открыть чат (OP)<newline><white>/chat slowmode <секунды></white> — задержка между сообщениями (OP)<newline><white>/chat reload</white> — перезагрузить конфигурацию<newline><white>/local</white>, <white>/global</white> — отправить сообщение<newline><white>/msg</white>, <white>/reply</white> — личные сообщения<newline><white>/msgtoggle</white> — отключить ЛС и уведомления<newline><white>/mention</white> — отключить упоминания<newline><white>/prefix</white> — установить Prefix (OP)"));
     return true;}
    String sub=args[0].toLowerCase(Locale.ROOT);
    if(sub.equals("lock")||sub.equals("unlock")){if(!sender.isOp())return noPermission(sender);chatLocked=sub.equals("lock");getConfig().set("chat-locked",chatLocked);saveConfig();sender.sendMessage(mini.deserialize(chatLocked?"<yellow>Чат закрыт для обычных игроков.":"<green>Чат снова открыт."));return true;}
    if(sub.equals("slowmode")){if(!sender.isOp())return noPermission(sender);if(args.length!=2){usage(sender,"/chat slowmode <0-3600>");return true;}try{int value=Integer.parseInt(args[1]);if(value<0||value>3600)throw new NumberFormatException();slowmodeSeconds=value;getConfig().set("slowmode-seconds",value);saveConfig();sender.sendMessage(mini.deserialize("<green>Slowmode: "+value+" сек."));}catch(NumberFormatException ex){sender.sendMessage(mini.deserialize("<red>Значение должно быть от 0 до 3600."));}return true;}
    if(sub.equals("reload")){if(!sender.hasPermission("chatproxis.admin"))return noPermission(sender);loadSettings();playerData.load();muteManager.load();playerSettings.load();prefixManager.load();ignoreManager.load();messageHistory.load();punishmentHistory.load();nametagManager.refreshAll();sendConfigured(sender,"messages.reload");return true;}
    if(sub.equals("nametag")){if(!(sender.isOp()))return noPermission(sender);boolean enabled=!getConfig().getBoolean("nametag.enabled",true);getConfig().set("nametag.enabled",enabled);saveConfig();nametagManager.refreshAll();sender.sendMessage(mini.deserialize(enabled?"<green>Prefix и Ping над головами включены.":"<yellow>Prefix и Ping скрыты. Обычные ники сохранены."));return true;}
    if(!(sender instanceof Player p)){sendConfigured(sender,"messages.player-only");return true;}
    ChatMode mode=ChatMode.parse(sub,null);if(mode==null){sender.sendMessage(mini.deserialize("<red>Использование: /chat <local|global|nametag|reload>"));return true;}
    playerData.setMode(p,mode);if(args.length>1){chatManager.send(p,String.join(" ",Arrays.copyOfRange(args,1,args.length)),mode);}else sendConfigured(sender,mode==ChatMode.LOCAL?"messages.mode-local":"messages.mode-global");return true;
   }
   case "local","global"->{if(!(sender instanceof Player p)){sendConfigured(sender,"messages.player-only");return true;}if(args.length==0){usage(sender,"/"+name+" <сообщение>");return true;}chatManager.send(p,String.join(" ",args),name.equals("local")?ChatMode.LOCAL:ChatMode.GLOBAL);return true;}
   case "me"->{if(!(sender instanceof Player p)){sendConfigured(sender,"messages.player-only");return true;}if(!sender.hasPermission("chatproxis.me"))return noPermission(sender);if(args.length==0){usage(sender,"/me <действие>");return true;}Bukkit.broadcast(mini.deserialize("<light_purple>* "+mini.escapeTags(p.getName()+" "+String.join(" ",args))+"</light_purple>"));return true;}
   case "msg"->{if(!(sender instanceof Player p)){sendConfigured(sender,"messages.player-only");return true;}if(args.length<2){usage(sender,"/msg <игрок> <сообщение>");return true;}Player target=Bukkit.getPlayerExact(args[0]);if(target==null){sendConfigured(sender,"messages.unknown-player");return true;}if(target.equals(p)){sender.sendMessage(mini.deserialize("<red>Нельзя отправить сообщение самому себе."));return true;}chatManager.sendPrivate(p,target,String.join(" ",Arrays.copyOfRange(args,1,args.length)));return true;}
   case "reply"->{if(!(sender instanceof Player p)){sendConfigured(sender,"messages.player-only");return true;}if(args.length==0){usage(sender,"/reply <сообщение>");return true;}UUID id=replies.get(p.getUniqueId());Player target=id==null?null:Bukkit.getPlayer(id);if(target==null){sendConfigured(sender,"messages.unknown-player");return true;}chatManager.sendPrivate(p,target,String.join(" ",args));return true;}
   case "mute"->{if(!sender.hasPermission("chatproxis.mute"))return noPermission(sender);if(args.length<3){usage(sender,"/mute <игрок> <1m|1h|1d|forever> <причина>");return true;}Player target=Bukkit.getPlayerExact(args[0]);if(target==null){sendConfigured(sender,"messages.unknown-player");return true;}String d=muteManager.mute(target,args[1],String.join(" ",Arrays.copyOfRange(args,2,args.length)),sender.getName());if(d==null){sender.sendMessage(mini.deserialize("<red>Неверная длительность. Максимум 365d."));return true;}sender.sendMessage(mini.deserialize("<green>Игрок "+mini.escapeTags(target.getName())+" получил мут на "+mini.escapeTags(d)+"."));target.sendMessage(mini.deserialize("<red>Вы получили мут на "+mini.escapeTags(d)+"."));punishmentHistory.add("MUTE",target,sender.getName(),String.join(" ",Arrays.copyOfRange(args,2,args.length)));return true;}
   case "unmute"->{if(!sender.hasPermission("chatproxis.unmute"))return noPermission(sender);if(args.length!=1){usage(sender,"/unmute <игрок>");return true;}Player target=Bukkit.getPlayerExact(args[0]);if(target==null){sendConfigured(sender,"messages.unknown-player");return true;}if(!muteManager.unmute(target)){sender.sendMessage(mini.deserialize("<red>У игрока нет активного мута."));return true;}sender.sendMessage(mini.deserialize("<green>Мут снят с игрока "+mini.escapeTags(target.getName())+"."));target.sendMessage(mini.deserialize("<green>Ваш мут снят."));punishmentHistory.add("UNMUTE",target,sender.getName(),"Мут снят");return true;}
   case "prefix"->{
    if(!sender.hasPermission("chatproxis.admin"))return noPermission(sender);
    if(args.length<2){usage(sender,"/prefix <игрок> <префикс> | /prefix set <игрок> <префикс> | /prefix clear <игрок>");return true;}
    boolean clear=args[0].equalsIgnoreCase("clear");
    boolean explicitSet=args[0].equalsIgnoreCase("set");
    int playerIndex=(clear||explicitSet)?1:0;
    if(args.length<=playerIndex){usage(sender,"/prefix <игрок> <префикс>");return true;}
    Player target=Bukkit.getPlayerExact(args[playerIndex]);
    if(target==null){sendConfigured(sender,"messages.unknown-player");return true;}
    if(clear){prefixManager.set(target,"");sender.sendMessage(mini.deserialize("<green>Prefix игрока "+mini.escapeTags(target.getName())+" очищен."));return true;}
    int valueIndex=playerIndex+1;
    if(args.length<=valueIndex){usage(sender,"/prefix <игрок> <префикс>");return true;}
    String prefix=String.join(" ",Arrays.copyOfRange(args,valueIndex,args.length));
    if(prefix.length()>128){sender.sendMessage(mini.deserialize("<red>Prefix не может быть длиннее 128 символов."));return true;}
    try{mini.deserialize(prefix);}catch(Exception ex){sender.sendMessage(mini.deserialize("<red>Некорректный MiniMessage-префикс."));return true;}
    prefixManager.set(target,prefix);
    sender.sendMessage(mini.deserialize("<green>Prefix игрока "+mini.escapeTags(target.getName())+" обновлён."));
    return true;
   }
   case "msgtoggle"->{if(!(sender instanceof Player p)){sendConfigured(sender,"messages.player-only");return true;}boolean on=playerSettings.toggleMessages(p);sender.sendMessage(mini.deserialize(on?"<green>Личные сообщения и уведомления снова включены.":"<yellow>Личные сообщения и уведомления об упоминаниях отключены."));return true;}
   case "mention"->{if(!(sender instanceof Player p)){sendConfigured(sender,"messages.player-only");return true;}boolean on=playerSettings.toggleMentions(p);sender.sendMessage(mini.deserialize(on?"<green>Уведомления об упоминаниях включены.":"<yellow>Уведомления об упоминаниях отключены."));return true;}
   case "ignore"->{if(!(sender instanceof Player p)){sendConfigured(sender,"messages.player-only");return true;}if(args.length!=1){usage(sender,"/ignore <игрок|list>");return true;}if(args[0].equalsIgnoreCase("list")){Set<UUID> ids=ignoreManager.list(p);if(ids.isEmpty())sender.sendMessage(mini.deserialize("<gray>Список игнорирования пуст."));else sender.sendMessage(mini.deserialize("<yellow>Игнорируются: "+mini.escapeTags(String.join(", ",ids.stream().map(id->{String n=Bukkit.getOfflinePlayer(id).getName();return n==null?id.toString():n;}).toList()))));return true;}Player target=Bukkit.getPlayerExact(args[0]);if(target==null){sendConfigured(sender,"messages.unknown-player");return true;}if(target.equals(p)){sender.sendMessage(mini.deserialize("<red>Нельзя игнорировать самого себя."));return true;}boolean added=ignoreManager.toggle(p,target);sender.sendMessage(mini.deserialize(added?"<yellow>Вы игнорируете "+mini.escapeTags(target.getName())+".":"<green>Игнорирование "+mini.escapeTags(target.getName())+" отключено."));return true;}
   case "unignore"->{if(!(sender instanceof Player p)){sendConfigured(sender,"messages.player-only");return true;}if(args.length!=1){usage(sender,"/unignore <игрок>");return true;}Player target=Bukkit.getPlayerExact(args[0]);if(target==null){sendConfigured(sender,"messages.unknown-player");return true;}if(!ignoreManager.isIgnoring(p,target)){sender.sendMessage(mini.deserialize("<red>Этот игрок не находится в списке игнорирования."));return true;}ignoreManager.toggle(p,target);sender.sendMessage(mini.deserialize("<green>Игнорирование "+mini.escapeTags(target.getName())+" отключено."));return true;}
   case "clearchat"->{if(!sender.isOp())return noPermission(sender);for(Player online:Bukkit.getOnlinePlayers())for(int i=0;i<100;i++)online.sendMessage(Component.empty());Bukkit.broadcast(mini.deserialize("<yellow>Чат очищен администратором."));return true;}
   case "mutelist"->{if(!sender.hasPermission("chatproxis.mute"))return noPermission(sender);List<String> active=muteManager.list();sender.sendMessage(mini.deserialize("<gold>Активные муты ("+active.size()+"):</gold>"));if(active.isEmpty())sender.sendMessage(mini.deserialize("<gray>Нет активных мутов."));else for(String line:active)sender.sendMessage(mini.deserialize("<gray>"+mini.escapeTags(line)+"</gray>"));return true;}
   case "checkmute"->{if(!sender.hasPermission("chatproxis.mute"))return noPermission(sender);if(args.length!=1){usage(sender,"/checkmute <игрок>");return true;}Player target=Bukkit.getPlayerExact(args[0]);if(target==null){sendConfigured(sender,"messages.unknown-player");return true;}String info=muteManager.describe(target);sender.sendMessage(mini.deserialize(info==null?"<green>У игрока нет активного мута.":"<yellow>"+mini.escapeTags(info)));return true;}
   case "punishhistory"->{if(!sender.hasPermission("chatproxis.mute"))return noPermission(sender);if(args.length!=1){usage(sender,"/punishhistory <ник>");return true;}List<String> rows=punishmentHistory.forPlayer(args[0],20);sender.sendMessage(mini.deserialize("<gold>История наказаний: "+mini.escapeTags(args[0])+"</gold>"));if(rows.isEmpty())sender.sendMessage(mini.deserialize("<gray>Записей нет."));else for(String row:rows)sender.sendMessage(mini.deserialize("<gray>"+mini.escapeTags(row)+"</gray>"));return true;}
   case "msghistory"->{if(!(sender instanceof Player p)){sendConfigured(sender,"messages.player-only");return true;}int amount=10;if(args.length>0)try{amount=Integer.parseInt(args[0]);}catch(NumberFormatException ex){sender.sendMessage(mini.deserialize("<red>Укажите число от 1 до 50."));return true;}if(amount<1||amount>50){sender.sendMessage(mini.deserialize("<red>Укажите число от 1 до 50."));return true;}List<String> lines=messageHistory.get(p,amount);sender.sendMessage(mini.deserialize("<gold>Последние личные сообщения:</gold>"));if(lines.isEmpty())sender.sendMessage(mini.deserialize("<gray>История пуста."));else for(String line:lines)sender.sendMessage(mini.deserialize("<gray>"+mini.escapeTags(messageHistory.format(line))+"</gray>"));return true;}
   default->{return false;}
  }
 }
 private boolean noPermission(CommandSender s){sendConfigured(s,"messages.no-permission");return true;}
 private void usage(CommandSender s,String value){s.sendMessage(mini.deserialize("<red>Использование: "+mini.escapeTags(value)));}
 public void sendConfigured(CommandSender s,String path){s.sendMessage(mini.deserialize(getConfig().getString(path,"<red>Неизвестное сообщение: "+path)));}
 public PlayerDataManager getPlayerData(){return playerData;}public MuteManager getMuteManager(){return muteManager;}public PlayerSettingsManager getPlayerSettings(){return playerSettings;}
 public PrefixManager getPrefixManager(){return prefixManager;}public NametagManager getNametagManager(){return nametagManager;}public IgnoreManager getIgnoreManager(){return ignoreManager;}public MessageHistoryManager getMessageHistory(){return messageHistory;}public PunishmentHistoryManager getPunishmentHistory(){return punishmentHistory;}public Map<UUID,UUID> getReplyTargets(){return replies;}
 public ChatMode getDefaultMode(){return defaultMode;}public long getCooldownNanos(){return cooldownNanos;}public double getRadiusSquared(){return radiusSquared;}public int getMaxMessageLength(){return maxMessageLength;}
 public void cleanupSession(UUID id){chatManager.cleanup(id);replies.remove(id);replies.values().removeIf(id::equals);}
 public boolean isNametagEnabled(){return getConfig().getBoolean("nametag.enabled",true);}public boolean isChatLocked(){return chatLocked;}public int getSlowmodeSeconds(){return slowmodeSeconds;}
}