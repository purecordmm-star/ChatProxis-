package ru.chatproxis;
import net.kyori.adventure.text.minimessage.MiniMessage;import org.bukkit.event.*;import org.bukkit.event.player.*;
public final class JoinQuitListener implements Listener {
 private final ChatProxisPlugin plugin;private final MiniMessage mini=MiniMessage.miniMessage();public JoinQuitListener(ChatProxisPlugin p){plugin=p;}
 @EventHandler public void join(PlayerJoinEvent e){e.joinMessage(null);plugin.getNametagManager().refresh(e.getPlayer());String key=e.getPlayer().hasPlayedBefore()?"join-message":"first-join-message";broadcast(key,e.getPlayer().getName());}
 @EventHandler public void quit(PlayerQuitEvent e){e.quitMessage(null);broadcast("quit-message",e.getPlayer().getName());plugin.getNametagManager().cleanup(e.getPlayer());plugin.cleanupSession(e.getPlayer().getUniqueId());}
 private void broadcast(String key,String player){String s=plugin.getConfig().getString("messages."+key,"");if(s!=null&&!s.isBlank())plugin.getServer().broadcast(mini.deserialize(s.replace("{player}",mini.escapeTags(player))));}
}