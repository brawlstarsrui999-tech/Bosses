package twix.deep;

import java.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.plugin.java.JavaPlugin;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import static java.lang.Math.*;

public final class DeepHorror extends JavaPlugin implements Listener {
    Fight f;
    Rewards rewards;
    public void onEnable(){
        saveDefaultConfig();
        rewards=new Rewards(this);
        Bukkit.getPluginManager().registerEvents(this,this);
        Bukkit.getScheduler().runTaskTimer(this,()->{
            if(f==null)return;
            try{if(!f.tick())remove();}
            catch(Exception ex){remove();getLogger().log(java.util.logging.Level.SEVERE,"Fight stopped",ex);}
        },1,1);
        Bukkit.getScheduler().runTaskTimer(this,rewards::flush,100,1200);
    }
    public void onDisable(){remove();}
    void remove(){if(f!=null){f.close();f=null;}}
    String msg(String id,Object... vars){
        String str=getConfig().getString(id.equals("bar")?id:"messages."+id,id);
        for(int i=0;i<vars.length;i+=2)str=str.replace("{"+vars[i]+"}",String.valueOf(vars[i+1]));
        return ChatColor.translateAlternateColorCodes('&',str);
    }
    public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(!sender.hasPermission("deephorror.admin"))return true;
        if(args.length==1&&args[0].equalsIgnoreCase("remove")){
            sender.sendMessage(msg(f==null?"missing":"removed"));remove();return true;
        }
        if(args.length!=5||!args[0].equalsIgnoreCase("spawn"))return false;
        if(f!=null){sender.sendMessage(msg("exists"));return true;}
        reloadConfig();
        World w=Bukkit.getWorld(args[1]);
        Location p;
        try{
            p=new Location(w,Double.parseDouble(args[2]),Double.parseDouble(args[3]),Double.parseDouble(args[4]));
            p.checkFinite();
            if(w==null||w.getDifficulty()==Difficulty.PEACEFUL||!w.getWorldBorder().isInside(p)
                ||p.getY()<w.getMinHeight()||p.getY()+5>w.getMaxHeight())throw new IllegalArgumentException();
        }catch(IllegalArgumentException e){sender.sendMessage(msg("invalid"));return true;}
        p.getChunk().load();
        f=new Fight(this,p);
        if(!f.mob.isValid()){remove();sender.sendMessage(msg("invalid"));return true;}
        Bukkit.broadcastMessage(msg("spawn","world",w.getName(),"x",p.getX(),"y",p.getY(),"z",p.getZ()));
        return true;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void hit(EntityDamageEvent e){
        if(f==null)return;
        if(e.getEntity()==f.mob){
            if(f.dead>0||f.age<f.t("spawn-ticks")||!(e.getDamageSource().getCausingEntity() instanceof Player)){
                e.setCancelled(true);return;
            }
            e.setDamage(e.getDamage()*f.factor*(1-clamp(f.n("resistance"),0,.99))*(f.phase==3?1+f.n("vulnerability"):1));
        }else if(e instanceof EntityDamageByEntityEvent a&&a.getDamager()==f.mob&&!f.attacking)e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void count(EntityDamageEvent e){
        if(f!=null&&e.getEntity()==f.mob&&e.getDamageSource().getCausingEntity() instanceof Player p){
            double amount=min(f.mob.getHealth(),e.getFinalDamage())/f.factor;
            if(amount>0){f.damage.merge(p.getUniqueId(),amount,Double::sum);f.names.put(p.getUniqueId(),p.getName());f.noise(p);}
        }
    }
    @EventHandler public void split(SlimeSplitEvent e){if(f!=null&&e.getEntity()==f.mob)e.setCancelled(true);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void death(EntityDeathEvent e){
        if(f==null)return;
        if(e.getEntity()==f.mob){
            e.getDrops().clear();e.setDroppedExp(0);f.win();
        }else if(e instanceof PlayerDeathEvent pd&&e.getDamageSource().getCausingEntity()==f.mob&&f.dead==0)
            f.eat(pd.getEntity());
    }
    @EventHandler(ignoreCancelled=true) public void jump(PlayerJumpEvent e){if(f!=null)f.noise(e.getPlayer());}
    @EventHandler(ignoreCancelled=true) public void swing(PrePlayerAttackEntityEvent e){if(f!=null)f.noise(e.getPlayer());}
    @EventHandler(ignoreCancelled=true) public void shoot(ProjectileLaunchEvent e){
        if(f!=null&&e.getEntity().getShooter() instanceof Player p)f.noise(p);
    }
    @EventHandler(ignoreCancelled=true) public void move(PlayerMoveEvent e){
        if(f!=null&&e.getPlayer().isSprinting()&&e.hasChangedPosition())f.noise(e.getPlayer());
    }
}
