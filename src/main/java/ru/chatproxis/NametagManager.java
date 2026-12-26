package ru.chatproxis;
import net.kyori.adventure.text.minimessage.MiniMessage;import org.bukkit.Bukkit;import org.bukkit.entity.Player;import org.bukkit.potion.PotionEffectType;import org.bukkit.scoreboard.*;
public final class NametagManager {
 private final ChatProxisPlugin plugin;private final MiniMessage mini=MiniMessage.miniMessage();
 public NametagManager(ChatProxisPlugin p){plugin=p;}
 public void start(){refreshAll();Bukkit.getScheduler().runTaskTimer(plugin,this::updatePing,40L,40L);}
 public void refreshAll(){for(Player p:Bukkit.getOnlinePlayers())refresh(p);}
 public void refresh(Player p){
  Scoreboard board=Bukkit.getScoreboardManager().getMainScoreboard();String id="cpx_"+p.getUniqueId().toString().replace("-","").substring(0,12);Team team=board.getTeam(id);if(team==null)team=board.registerNewTeam(id);
  if(!team.hasEntry(p.getName())){Team old=board.getEntryTeam(p.getName());if(old!=null&&!old.equals(team))old.removeEntry(p.getName());team.addEntry(p.getName());}
  boolean enabled=plugin.isNametagEnabled();String prefix=enabled?plugin.getPrefixManager().get(p):"";
  String left=prefix.isBlank()?"<gray>|</gray> ":prefix+" <gray>|</gray> ";
  team.prefix(mini.deserialize(enabled?left:""));team.suffix(mini.deserialize(enabled?" <gray>|</gray> "+pingText(p):""));
  team.setOption(Team.Option.NAME_TAG_VISIBILITY,p.hasPotionEffect(PotionEffectType.INVISIBILITY)?Team.OptionStatus.NEVER:Team.OptionStatus.ALWAYS);
 }
 private void updatePing(){for(Player p:Bukkit.getOnlinePlayers())refresh(p);}
 private String pingText(Player p){int ping=p.getPing();if(ping<0)return "<gray>?";int good=plugin.getConfig().getInt("ping.good-max",80),mid=plugin.getConfig().getInt("ping.medium-max",150);return ping<=good?"<green>"+ping+"ms</green>":ping<=mid?"<yellow>"+ping+"ms</yellow>":"<red>"+ping+"ms</red>";}
 public void shutdown(){for(Player p:Bukkit.getOnlinePlayers())cleanup(p);}\n public void cleanup(Player p){Scoreboard b=Bukkit.getScoreboardManager().getMainScoreboard();String id="cpx_"+p.getUniqueId().toString().replace("-","").substring(0,12);Team t=b.getTeam(id);if(t!=null){t.removeEntry(p.getName());if(t.getEntries().isEmpty())t.unregister();}}
}