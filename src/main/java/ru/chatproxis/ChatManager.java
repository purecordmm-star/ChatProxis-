package ru.chatproxis;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ChatManager implements Listener {
 private final ChatProxisPlugin plugin;private final Map<UUID,Long> lastMessage=new ConcurrentHashMap<>();private final Map<UUID,Long> lastSlowMessage=new ConcurrentHashMap<>();private final MiniMessage mini=MiniMessage.miniMessage();
 public ChatManager(ChatProxisPlugin p){plugin=p;}
 @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void onChat(AsyncChatEvent e){
  e.setCancelled(true);Player sender=e.getPlayer();String text=PlainTextComponentSerializer.plainText().serialize(e.message());
  Bukkit.getScheduler().runTask(plugin,()->dispatch(sender,text,null));
 }
 public void send(Player sender,String text,ChatMode mode){dispatch(sender,text,mode);}
 private void dispatch(Player sender,String raw,ChatMode forced){
  if(!sender.isOnline())return;if(plugin.isChatLocked()&&!sender.hasPermission("chatproxis.admin")){plugin.sendConfigured(sender,"messages.chat-locked");return;}int slow=plugin.getSlowmodeSeconds();long slowNow=System.currentTimeMillis(),slowLast=lastSlowMessage.getOrDefault(sender.getUniqueId(),0L);if(slow>0&&slowNow-slowLast<slow*1000L&&!sender.hasPermission("chatproxis.admin")){sender.sendMessage(mini.deserialize("<red>Подождите перед следующим сообщением."));return;}if(plugin.getMuteManager().isMuted(sender)){plugin.sendConfigured(sender,"messages.muted");return;}
  long now=System.nanoTime(),last=lastMessage.getOrDefault(sender.getUniqueId(),0L);
  if(now-last<plugin.getCooldownNanos()){plugin.sendConfigured(sender,"messages.cooldown");return;}
  String text=raw.strip();if(text.isEmpty())return;if(text.startsWith("!")){forced=ChatMode.GLOBAL;text=text.substring(1).stripLeading();}if(text.isEmpty())return;
  if(text.length()>plugin.getMaxMessageLength()){plugin.sendConfigured(sender,"messages.too-long");return;}lastMessage.put(sender.getUniqueId(),now);if(slow>0)lastSlowMessage.put(sender.getUniqueId(),slowNow);if(slow>0)lastSlowMessage.put(sender.getUniqueId(),slowNow);
  ChatMode mode=forced==null?plugin.getPlayerData().getMode(sender):forced;
  Component body=highlightMentions(sender,text);
  String fmt=plugin.getConfig().getString(mode==ChatMode.GLOBAL?"messages.global-format":"messages.local-format","{prefix}{player}: {message}");
  String rawPrefix=plugin.getPrefixManager().get(sender);
  String prefixPart=rawPrefix==null||rawPrefix.isBlank()?"":rawPrefix+" ";
  fmt=fmt.replace("{prefix}",prefixPart);
  Component output=mini.deserialize(fmt.replace("{player}",mini.escapeTags(sender.getName())).replace("{message}","<reset>"+mini.serialize(body)));
  int count=0;for(Player viewer:Bukkit.getOnlinePlayers()){
   if(!viewer.equals(sender)&&plugin.getIgnoreManager().isIgnoring(viewer,sender))continue;if(mode==ChatMode.GLOBAL||(viewer.getWorld().equals(sender.getWorld())&&viewer.getLocation().distanceSquared(sender.getLocation())<=plugin.getRadiusSquared())){viewer.sendMessage(output);count++;}
  }
  if(mode==ChatMode.LOCAL&&count==1)plugin.sendConfigured(sender,"messages.no-recipients");
 }
 private Component highlightMentions(Player sender,String text){
  List<Player> candidates=new ArrayList<>(Bukkit.getOnlinePlayers());candidates.removeIf(p->p.equals(sender)||!sender.canSee(p));
  candidates.sort(Comparator.comparingInt((Player p)->p.getName().length()).reversed());
  if(candidates.isEmpty())return Component.text(text);
  StringBuilder names=new StringBuilder();for(Player p:candidates){if(names.length()>0)names.append('|');names.append(Pattern.quote(p.getName()));}
  Pattern pattern=Pattern.compile("(?<![A-Za-z0-9_])@?("+names+")(?![A-Za-z0-9_])",Pattern.CASE_INSENSITIVE);
  Matcher matcher=pattern.matcher(text);Component result=Component.empty();int cursor=0;Set<UUID> notified=new HashSet<>();
  while(matcher.find()){
   if(matcher.start()>cursor)result=result.append(Component.text(text.substring(cursor,matcher.start())));
   String found=matcher.group(1);Player target=null;
   for(Player p:candidates)if(p.getName().equalsIgnoreCase(found)){target=p;break;}
   if(target==null){result=result.append(Component.text(matcher.group()));}
   else{
    result=result.append(Component.text("@"+target.getName(),NamedTextColor.YELLOW));
    if(plugin.getPlayerSettings().acceptsMentions(target)){
     target.sendMessage(Component.text("Вас упомянул "+sender.getName()+".",NamedTextColor.YELLOW));
     target.playSound(target.getLocation(),Sound.ENTITY_EXPERIENCE_ORB_PICKUP,0.35f,1.35f);
    }
   }
   cursor=matcher.end();
  }
  if(cursor<text.length())result=result.append(Component.text(text.substring(cursor)));return result;
 }
 public void sendPrivate(Player sender,Player target,String text){
  if(!sender.isOnline()||!target.isOnline())return;
  if(plugin.getMuteManager().isMuted(sender)){plugin.sendConfigured(sender,"messages.muted");return;}
  if(!plugin.getPlayerSettings().acceptsMessages(target)){sender.sendMessage(mini.deserialize("<red>Игрок отключил личные сообщения."));return;}
  if(plugin.getIgnoreManager().isIgnoring(target,sender)){sender.sendMessage(mini.deserialize("<red>Игрок игнорирует ваши сообщения."));return;}
  if(text.isBlank()||text.length()>plugin.getMaxMessageLength()){plugin.sendConfigured(sender,"messages.too-long");return;}
  String fmt=plugin.getConfig().getString("messages.private-format","<light_purple>[ЛС] {from} -> {to}: {message}");
  Component component=mini.deserialize(fmt.replace("{from}",mini.escapeTags(sender.getName())).replace("{to}",mini.escapeTags(target.getName())).replace("{message}",mini.escapeTags(text)));
  sender.sendMessage(component);target.sendMessage(component);plugin.getMessageHistory().add(sender,target,text);
  plugin.getReplyTargets().put(sender.getUniqueId(),target.getUniqueId());plugin.getReplyTargets().put(target.getUniqueId(),sender.getUniqueId());
 }
 public void cleanup(UUID id){lastMessage.remove(id);lastSlowMessage.remove(id);}
}