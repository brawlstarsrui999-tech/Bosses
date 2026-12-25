package voidboss;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import java.util.*;
import static java.lang.Math.*;

public final class SoulEater extends JavaPlugin implements Listener {
    final List<Fight> fights=new ArrayList<>();
    public void onEnable(){
        saveDefaultConfig();
        // Merge missing keys from the bundled defaults into existing installations.
        getConfig().options().copyDefaults(true);
        saveConfig();
        Bukkit.getPluginManager().registerEvents(this,this);
        Bukkit.getScheduler().runTaskTimer(this,()->{
            for(Fight f:List.copyOf(fights)){
                try {if(f.tick())continue;}
                catch(RuntimeException ex){getLogger().log(java.util.logging.Level.SEVERE,"Ошибка боя",ex);}
                f.clear();
                fights.remove(f);
            }
        },1,1);
    }
    public void onDisable(){fights.forEach(Fight::clear);fights.clear();}
    public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args){
        if(args.length!=1)return false;
        if(args[0].equalsIgnoreCase("remove")){
            fights.forEach(Fight::clear);fights.clear();
            sender.sendMessage("Пожиратели душ и духи удалены.");
            return true;
        }
        if(!args[0].equalsIgnoreCase("spawn")||!(sender instanceof Player p))return false;
        Location l=p.getLocation();
        if(l.getWorld().getDifficulty()==Difficulty.PEACEFUL){
            p.sendMessage("Выберите сложность выше мирной.");return true;
        }
        float angle=(float)toRadians(-l.getYaw());
        l.add(4*sin(angle),0,4*cos(angle));
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=0;y<6;y++)
            if(!l.clone().add(x,y,z).getBlock().isPassable()){
                p.sendMessage("Освободите площадку высотой 6 блоков в четырёх блоках перед собой.");return true;
            }
        Fight f=new Fight(l,angle+(float)PI);
        fights.add(f);
        p.sendMessage("Пожиратель душ призван.");
        return true;
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR)
    public void hurt(EntityDamageEvent e){
        for(Fight f:fights)if(e.getEntity().equals(f.mob)&&e.getFinalDamage()>0){
            f.pain=10;
            if(e.getDamageSource().getCausingEntity() instanceof Player p)f.last=p.getName();
            f.sound("entity.warden.hurt",.65f);
        }
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGHEST)
    public void death(EntityDeathEvent e){
        for(Fight f:fights){
            boolean boss=e.getEntity().equals(f.mob);
            if(!boss&&!f.souls.containsKey(e.getEntity()))continue;
            e.getDrops().clear();e.setDroppedExp(0);
            if(boss&&f.dying==0){
                f.dying=1;f.origin=f.mob.getLocation();
                f.bar.removeAll();f.purge();
                f.sound("entity.warden.death",.65f);
            }
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void rewardXp(EntityDeathEvent e){
        if(fights.stream().noneMatch(f->f.mob.equals(e.getEntity())))return;
        Player killer=e.getEntity().getKiller();
        if(killer==null && e.getDamageSource().getCausingEntity() instanceof Player player)killer=player;
        long xp=getConfig().getLong("rpg-xp");
        if(killer==null||xp<=0||!Bukkit.getPluginManager().isPluginEnabled("RPGPlugin"))return;
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"rpgplugin:rpg admin addxp "+killer.getName()+" "+xp);
    }
    double number(String k,double min,double max){return clamp(getConfig().getDouble(k),min,max);}
    void prepare(Mob m,double hp,double scale){
        m.setInvisible(true);m.setSilent(true);m.setPersistent(false);
        m.setRemoveWhenFarAway(false);m.setCanPickupItems(false);
        m.getEquipment().clear();
        m.getAttribute(Attribute.SCALE).setBaseValue(scale);
        m.getAttribute(Attribute.MAX_HEALTH).setBaseValue(hp);
        m.setHealth(m.getAttribute(Attribute.MAX_HEALTH).getValue());
        m.getAttribute(Attribute.KNOCKBACK_RESISTANCE).setBaseValue(1);
    }
    enum Move { CLAW, WAVE, SUMMON }
    final class Fight {
        final WitherSkeleton mob;
        final World world;
        final Rig rig;
        final double maxHp;
        final double range=number("target-range",5,96);
        final double clawRadius=number("claw.radius",2,16);
        final double waveRadius=number("wave.radius",2,24);
        final double spiritRadius=number("spirits.spawn-radius",2,24);
        final double spiritStep=number("spirits.speed",.1,16)/20;
        final double healing=number("spirits.heal-percent",0,100)/100;
        final double threshold=number("rage.threshold-percent",0,100)/100;
        final double rageSpeed=number("rage.speed-multiplier",.1,4);
        final double rageCooldown=number("rage.cooldown-multiplier",.1,2);
        final BossBar bar=Bukkit.createBossBar("Пожиратель душ",BarColor.PURPLE,BarStyle.SOLID);
        final Map<Vex,ItemDisplay> souls=new HashMap<>();
        final Set<UUID> struck=new HashSet<>();
        Location origin,center;
        int age,dying,pain,feed,clawAt=45,waveAt=130,summonAt=210,impact,rest,wave,wind;
        float yaw,speed,step;
        boolean rage;
        Move move;
        String last;
        Fight(Location l,float facing){
            origin=l;world=l.getWorld();yaw=facing;
            mob=world.spawn(l,WitherSkeleton.class,m->{
                prepare(m,number("health",1,1024),2.12);
                m.setInvulnerable(true);
                m.addScoreboardTag("souleater_boss");
                m.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(number("speed",.01,1));
                m.getAttribute(Attribute.FOLLOW_RANGE).setBaseValue(range);
            });
            maxHp=mob.getAttribute(Attribute.MAX_HEALTH).getValue();
            Bukkit.getMobGoals().removeAllGoals(mob);
            rig=new Rig(l,(float)toRadians(number("model-yaw-offset",-360,360)));
            animate();
            sound("entity.warden.emerge",.7f);
        }
        void sound(String key,float pitch){world.playSound(origin,key,2f,pitch);}
        void purge(){souls.forEach((v,d)->{v.remove();d.remove();});souls.clear();}
        void clear(){purge();mob.remove();rig.clear();bar.removeAll();}
        List<Player> targets(){
            return world.getPlayers().stream().filter(p->!p.isDead()&&
                (p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE)
                &&p.getLocation().distanceSquared(origin)<range*range).toList();
        }
        int cooldown(String key){return (int)(number(key+".cooldown",1,3600)*20*(rage?rageCooldown:1));}
        void start(Move next){
            move=next;
            mob.getPathfinder().stopPathfinding();
            double warning=switch(next){
                case CLAW->number("claw.warning",.5,10);
                case WAVE->number("wave.warning",.5,10);
                case SUMMON->1.3;
            };
            wind=max(10,(int)round(20*(warning-(rage?number("rage.warning-reduction",0,5):0))));
            impact=age+wind;
            center=origin.clone();
            String msg=switch(next){
                case CLAW->"⚠ Когти • отойдите за дугу!";
                case WAVE->"⚠ Волна • перепрыгните кольцо!";
                case SUMMON->"✦ Уничтожьте духов до поглощения!";
            };
            for(Player p:bar.getPlayers())p.sendActionBar(Component.text(msg,NamedTextColor.LIGHT_PURPLE));
            sound("block.respawn_anchor.charge",.65f);
        }
        void ring(double r,boolean arc,boolean active){
            int n=(int)(12+r*(arc?5:10));
            var color=new Particle.DustOptions(Color.fromRGB(active?0xA126FF:0xF474FF),active?1.65f:1.15f);
            for(int i=0;i<=n;i++){
                double a=arc?yaw+2.4*i/n-1.2:2*PI*i/n;
                Location l=center.clone().add(sin(a)*r,.18,cos(a)*r);
                world.spawnParticle(Particle.DUST,l,1,0,0,0,0,color);
                if(active&&i%3==0)world.spawnParticle(Particle.SMOKE,l,1,0,.15,0,0);
            }
        }
        void hit(List<Player> players,double radius,boolean arc){
            for(Player p:players){
                Vector delta=p.getLocation().subtract(center).toVector();
                double y=delta.getY(),d=delta.setY(0).length();
                if(arc){
                    if(abs(y)>3||d>clawRadius||delta.getX()*sin(yaw)+delta.getZ()*cos(yaw)<d*cos(1.2))continue;
                }else if(y>.78||y< -1.5||abs(d-radius)>.52||!struck.add(p.getUniqueId()))continue;
                p.damage(number(arc?"claw.damage":"wave.damage",0,1000),mob);
                if(d>.01)p.setVelocity(delta.multiply(.72/d).setY(.32));
            }
        }
        void action(List<Player> players){
            int left=impact-age;
            if(left>0&&age%4==0){
                if(move==Move.CLAW){ring(clawRadius,true,false);ring(clawRadius*.6,true,false);}
                if(move==Move.WAVE){ring(waveRadius,false,false);ring(3.0*left/wind,false,false);}
                if(move==Move.SUMMON)ring(spiritRadius,false,false);
            }
            if(left==0)switch(move){
                case CLAW->{
                    sound("entity.player.attack.sweep",.52f);
                    for(int i=1;i<=5;i++)ring(i*clawRadius/5,true,true);
                    hit(players,clawRadius,true);clawAt=age+cooldown("claw");
                }
                case WAVE->{
                    sound("entity.warden.sonic_boom",.65f);
                    wave=1;struck.clear();waveAt=age+cooldown("wave");
                }
                case SUMMON->{summon();summonAt=age+cooldown("spirits");}
            }
            if(left<=-14){move=null;rest=age+(rage?6:14);}
        }
        void summon(){
            int count=(int)number("spirits.count",1,12);
            sound("entity.evoker.prepare_summon",.8f);
            for(int i=0;i<count;i++){
                double a=2*PI*i/count;
                Location l=origin.clone().add(spiritRadius*sin(a),.85,spiritRadius*cos(a));
                Vex v=world.spawn(l,Vex.class,m->{
                    prepare(m,number("spirits.health",1,1024),1.55);
                    m.setAI(false);m.setGravity(false);m.addScoreboardTag("souleater_spirit");
                });
                souls.put(v,Rig.display(l,"soul"));
            }
        }
        void spirits(){
            souls.entrySet().removeIf(entry->{
                Vex v=entry.getKey();ItemDisplay d=entry.getValue();
                if(!v.isValid()||!d.isValid()||v.getWorld()!=world){d.remove();v.remove();return true;}
                Location l=v.getLocation();
                Vector delta=origin.clone().add(0,1,0).subtract(l).toVector();
                if(delta.length()<1.15){
                    mob.setHealth(min(maxHp,mob.getHealth()+maxHp*healing));
                    feed=18;sound("block.respawn_anchor.set_spawn",1.5f);
                    world.spawnParticle(Particle.REVERSE_PORTAL,origin.clone().add(0,3,0),60,.65,.65,.65,.06);
                    v.remove();d.remove();return true;
                }
                l.add(delta.normalize().multiply(spiritStep));
                v.teleport(l);
                l.add(0,.5+.13*sin(age*.2),0);l.setYaw(age*6);
                d.teleport(l);
                world.spawnParticle(Particle.WITCH,l,2,.12,.12,.12,0);
                return false;
            });
        }
        void animate(){
            float charge=0,hit=0;
            if(move!=null&&dying==0){
                float t=age-impact;
                charge=Rig.smooth((wind+t)/(wind-5))*(1-Rig.smooth((t+5)/6));
                hit=Rig.smooth((t+5)/6)*(1-Rig.smooth(t/14));
            }
            rig.animate(origin,yaw,age,step,speed,pain/10f,max(feed/18f,move==Move.SUMMON?charge:0),
                move==Move.CLAW?charge:0,move==Move.WAVE?charge:0,move==Move.SUMMON?0:hit,dying/40f);
        }
        boolean tick(){
            age++;
            if(dying>0){
                if(++dying>=40){
                    world.spawnParticle(Particle.DRAGON_BREATH,origin,100,.7,.6,.7,.04,1f);
                    if(last!=null)for(String s:getConfig().getStringList("rewards"))
                        Bukkit.dispatchCommand(Bukkit.getConsoleSender(),s.replace("%player%",last));
                    return false;
                }
                animate();return true;
            }
            if(!mob.isValid()||mob.getWorld()!=world||rig.bones.values().stream().anyMatch(d->!d.isValid()))return false;
            double travel=mob.getLocation().distance(origin);
            speed+=.27f*((float)min(1,travel*6)-speed);step+=travel*1.75f;
            origin=mob.getLocation();
            pain=max(0,pain-1);feed=max(0,feed-1);
            if(age%10==1){
                var near=world.getNearbyPlayers(origin,max(48,range));
                for(Player p:bar.getPlayers())if(!near.contains(p))bar.removePlayer(p);
                for(Player p:near)if(!bar.getPlayers().contains(p))bar.addPlayer(p);
            }
            if(!rage&&mob.getHealth()<=maxHp*threshold){
                rage=true;rig.rage();bar.setTitle("Пожиратель душ • ЯРОСТЬ");
                sound("entity.warden.roar",1.2f);
                summonAt=min(summonAt,age+cooldown("spirits"));
                clawAt=min(clawAt,age+cooldown("claw"));waveAt=min(waveAt,age+cooldown("wave"));
            }
            spirits();
            bar.setProgress(min(1,mob.getHealth()/maxHp));
            if(age%2==0)world.spawnParticle(Particle.PORTAL,origin.clone().add(0,2,0),age<40?40:rage?10:4,.7,1,.7,.3);
            if(age==40)mob.setInvulnerable(false);
            List<Player> players=targets();
            if(age>=40&&move==null){
                Player target=players.stream().min(Comparator.comparingDouble(p->p.getLocation().distanceSquared(origin))).orElse(null);
                if(target==null)mob.getPathfinder().stopPathfinding();
                else{
                    Vector dir=target.getLocation().subtract(origin).toVector();
                    double turn=atan2(dir.getX(),dir.getZ())-yaw;
                    yaw+=clamp(atan2(sin(turn),cos(turn)),-.22,.22);
                    double distance=dir.length();
                    if(age>=rest&&wave==0){
                        if(age>=summonAt&&souls.isEmpty())start(Move.SUMMON);
                        else if(age>=waveAt&&distance<waveRadius)start(Move.WAVE);
                        else if(age>=clawAt&&distance<=clawRadius*.9&&cos(turn)>.8)start(Move.CLAW);
                    }
                    if(move==null&&age%6==0){
                        if(distance>min(2.6,clawRadius*.8))mob.getPathfinder().moveTo(target,rage?rageSpeed:1);
                        else mob.getPathfinder().stopPathfinding();
                    }
                }
            }
            if(move!=null)action(players);
            if(wave>0){
                double radius=min(waveRadius,wave*.4);
                ring(radius,false,true);hit(players,radius,false);
                wave=radius>=waveRadius?0:wave+1;
            }
            if(age%2==0)animate();
            return true;
        }
    }
}
