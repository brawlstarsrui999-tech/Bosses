package twix.mahoraga;

import java.util.*;
import static java.lang.Math.*;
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

public final class Mahoraga extends JavaPlugin implements Listener {
    private final Map<Entity,Fight> fights=new HashMap<>();
    public void onEnable(){
        saveDefaultConfig();
        Bukkit.getPluginManager().registerEvents(this,this);
        Bukkit.getScheduler().runTaskTimer(this,()->{
            for(Fight f:List.copyOf(fights.values())){
                try { if(f.tick())continue; }
                catch(RuntimeException ex){getLogger().log(java.util.logging.Level.SEVERE,"Ошибка боя",ex);}
                fights.remove(f.mob);
                f.clear();
            }
        },1,1);
    }
    public void onDisable(){fights.values().forEach(Fight::clear);fights.clear();}
    public boolean onCommand(CommandSender sender,Command cmd,String label,String[] a){
        if(a.length!=1)return false;
        if(a[0].equalsIgnoreCase("remove")){
            fights.values().forEach(Fight::clear);fights.clear();
            sender.sendMessage("Все Махораги удалены.");return true;
        }
        if(!a[0].equalsIgnoreCase("spawn")||!(sender instanceof Player p))return false;
        Location l=p.getLocation();
        if(l.getWorld().getDifficulty()==Difficulty.PEACEFUL){
            p.sendMessage("Нужна сложность выше мирной.");return true;
        }
        float angle=(float)toRadians(-l.getYaw());
        l.add(5*sin(angle),0,5*cos(angle));
        if(!space(l,6)||l.clone().subtract(0,.3,0).getBlock().isPassable()){
            p.sendMessage("Нужна ровная площадка высотой 6 блоков в пяти блоках перед вами.");return true;
        }
        Fight f=new Fight(l,angle+(float)PI);
        fights.put(f.mob,f);
        sender.sendMessage("Махорага призван.");return true;
    }
    boolean space(Location l,int height){
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=0;y<height;y++)
            if(!l.clone().add(x,y,z).getBlock().isPassable())return false;
        return true;
    }
    double cfg(String path,double lo,double hi){return clamp(getConfig().getDouble(path),lo,hi);}
    long now(){return System.nanoTime()/1_000_000;}
    String type(EntityDamageEvent e){return e.getDamageSource().getDamageType().getKey().getKey();}

    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void reduce(EntityDamageEvent e){
        Fight f=fights.get(e.getEntity());
        if(f==null)return;
        int percent=f.memory.resistance(type(e),now());
        if(percent>0)e.setDamage(e.getDamage()*(100-percent)/100);
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR)
    public void count(EntityDamageEvent e){
        if(e.getFinalDamage()<=0)return;
        Fight f=fights.get(e.getEntity());
        if(f!=null&&e.getDamageSource().getCausingEntity()!=null){
            f.hurt=8;
            String key=type(e);
            int level=f.memory.received(key,now());
            if(level>0){
                f.adapt=16;
                f.sound("twixmaho:wheel",1f);
                f.burst(5,0xFFCC40);
                f.warn("✧ Адаптация • "+key+" • "+level+"%");
            }
        }
        if(e.getEntity() instanceof Player victim){
            Fight source=fights.get(e.getDamageSource().getCausingEntity());
            if(source!=null&&victim.equals(source.attacking)&&source.memory.landedHit()){
                source.mob.setHealth(min(source.hp,source.mob.getHealth()+source.hp*.1));
                source.burst(2.8,0x61FFB3);
                source.sound("block.amethyst_block.chime",.8f);
                source.warn("✦ Три попадания • восстановление 10%");
            }
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void die(EntityDeathEvent e){
        Fight f=fights.get(e.getEntity());
        if(f==null||f.dead>0)return;
        f.dead=1;f.bar.removeAll();f.sound("twixmaho:death",1f);
        e.getDrops().clear();e.setDroppedExp(0);
        Player p=e.getEntity().getKiller();
        if(p==null&&e.getDamageSource().getCausingEntity() instanceof Player attacker)p=attacker;
        if(p==null)return;
        long xp=getConfig().getLong("rpg-xp");
        if(xp>0&&Bukkit.getPluginManager().isPluginEnabled("RPGPlugin"))
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(),"rpgplugin:rpg admin addxp "+p.getName()+" "+xp);
        for(String reward:getConfig().getStringList("rewards"))
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(),reward.replace("%player%",p.getName()));
    }

    enum Move {blade,leap,slash}
    final class Fight {
        final World world;
        final WitherSkeleton mob;
        final Rig rig;
        final BossBar bar=Bukkit.createBossBar("Махорага",BarColor.YELLOW,BarStyle.SOLID);
        final Adaptation memory=new Adaptation();
        final double hp,range=cfg("target-range",6,64),blade=cfg("blade.radius",3,12),
            radius=cfg("leap.radius",2,10),jumpRange=cfg("leap.range",5,24),
            reach=cfg("slash.range",5,32),width=cfg("slash.width",2,10);
        final Set<UUID> cut=new HashSet<>();
        final int[] ready={96,162,237};
        int age,dead,hurt,adapt,rest,wind,impact,flight;
        float yaw,speed,stride;
        boolean rage;
        Move move;
        Player attacking;
        Location pos,start,goal;
        Vector forward,side;
        double travelled;
        Fight(Location l,float angle){
            world=l.getWorld();pos=l;yaw=angle;
            mob=world.spawn(l,WitherSkeleton.class,m->{
                m.setInvisible(true);m.setSilent(true);m.setPersistent(false);
                m.setRemoveWhenFarAway(false);m.setCanPickupItems(false);
                m.getEquipment().clear();m.addScoreboardTag("twixmaho_boss");
                m.getAttribute(Attribute.SCALE).setBaseValue(2.1);
                m.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(cfg("speed",.01,.8));
                m.getAttribute(Attribute.FOLLOW_RANGE).setBaseValue(range);
                m.getAttribute(Attribute.KNOCKBACK_RESISTANCE).setBaseValue(1);
                m.getAttribute(Attribute.MAX_HEALTH).setBaseValue(cfg("health",1,1024));
                m.setHealth(m.getAttribute(Attribute.MAX_HEALTH).getValue());
                m.setInvulnerable(true);
            });
            hp=mob.getHealth();
            Bukkit.getMobGoals().removeAllGoals(mob);
            rig=new Rig(l,(float)toRadians(cfg("model-yaw-offset",-360,360)));
            animate();sound("twixmaho:ritual",1f);
        }
        void clear(){bar.removeAll();rig.clear();mob.remove();}
        void sound(String id,float pitch){world.playSound(pos,id,1.6f,pitch);}
        void warn(String msg){
            for(Player p:bar.getPlayers())p.sendActionBar(Component.text(msg,NamedTextColor.GOLD));
        }
        void burst(double y,int rgb){
            world.spawnParticle(Particle.DUST,pos.clone().add(0,y,0),55,.8,.5,.8,0,
                new Particle.DustOptions(Color.fromRGB(rgb),1.6f));
        }
        void dot(Location l,int color){
            world.spawnParticle(Particle.DUST,l,1,0,0,0,0,new Particle.DustOptions(Color.fromRGB(color),1.5f));
        }
        void ring(Location center,double r,double arc,boolean hit){
            int n=(int)(r*arc*5+12);
            for(int i=0;i<=n;i++){
                double a=yaw-arc+2*arc*i/n;
                dot(center.clone().add(r*sin(a),.18,r*cos(a)),hit?0xBA68FF:0xFFB82B);
            }
        }
        void slashLine(double distance,boolean hit){
            Location c=start.clone().add(forward.clone().multiply(distance));
            for(double x=-width/2;x<=width/2;x+=.22){
                Location point=c.clone().add(side.clone().multiply(x)).add(0,hit?1+.28*x:.2,0);
                dot(point,hit?0xFFF1AF:0xFFB82B);
                if(hit)dot(point.add(0,.25,0),0xAA40FF);
            }
        }
        void hit(Player p){
            attacking=p;
            try{p.damage(cfg(move+".damage",0,1000),mob);}
            finally{attacking=null;}
        }
        void begin(Move m,Player target){
            move=m;start=pos.clone();goal=target.getLocation();
            forward=new Vector(sin(yaw),0,cos(yaw));side=new Vector(cos(yaw),0,-sin(yaw));
            mob.getPathfinder().stopPathfinding();
            wind=(int)round(20*cfg(move+".warning",.7,6));
            impact=age+wind;flight=0;travelled=0;cut.clear();
            warn(switch(m){
                case blade->"⚠ Клинок • выйдите за дугу!";
                case leap->"⚠ Прыжок • покиньте круг!";
                case slash->"⚠ Разрез • уходите в сторону!";
            });
            sound("block.respawn_anchor.charge",1.25f);
        }
        Location arc(double t){
            return start.clone().add(goal.clone().subtract(start).toVector().multiply(t)).add(0,12*t*(1-t),0);
        }
        boolean jumpSafe(Player target){
            goal=target.getLocation();start=pos.clone();
            if(!target.isOnGround()||abs(goal.getY()-start.getY())>2)return false;
            for(int i=1;i<=16;i++)if(!space(arc(i/16d),6))return false;
            return true;
        }
        void finish(){
            ready[move.ordinal()]=age+(int)(20*cfg(move+".cooldown",1,300)*(rage?cfg("rage.cooldown-multiplier",.1,1):1));
            move=null;rest=age+(rage?7:14);flight=0;mob.setGravity(true);mob.setFallDistance(0);
        }
        void action(List<Player> players){
            int t=age-impact;
            if(t<0){
                if(age%3==0)switch(move){
                    case blade->ring(start,blade,1.48,false);
                    case leap->ring(goal,radius,PI,false);
                    case slash->{for(double d=1;d<=reach;d+=2)slashLine(d,false);}
                }
                return;
            }
            if(move==Move.leap&&t<16){
                flight=t+1;mob.setGravity(false);mob.setVelocity(new Vector());
                Location next=arc(flight/16d);
                if(!space(next,6)||!mob.teleport(next)){finish();return;}
                mob.setFallDistance(0);pos=mob.getLocation();
                ring(goal,radius,PI,false);return;
            }
            if(move==Move.slash&&travelled<reach){
                if(t==0)sound("twixmaho:cut",.8f);
                travelled=min(reach,travelled+.85);
                slashLine(travelled,true);
                for(Player p:players){
                    Vector delta=p.getLocation().subtract(start).toVector();
                    if(abs(delta.dot(side))<=width/2&&abs(delta.getY())<2.1&&
                        abs(delta.dot(forward)-travelled)<.9&&cut.add(p.getUniqueId()))hit(p);
                }
                return;
            }
            boolean jumping=move==Move.leap;
            int elapsed=t-(jumping?16:0);
            if(elapsed==0){
                flight=0;mob.setGravity(true);mob.setFallDistance(0);
                Location c=jumping?goal:start;
                double r=jumping?radius:blade;
                sound(jumping?"twixmaho:crash":"twixmaho:cut",1f);
                for(int i=1;i<=4;i++)ring(c,r*i/4,jumping?PI:1.48,true);
                for(Player p:players){
                    Vector delta=p.getLocation().subtract(c).toVector();
                    if(abs(delta.getY())>2.5)continue;
                    double d=delta.setY(0).length();
                    if(d<=r&&(jumping||delta.dot(forward)>=d*cos(1.48)))hit(p);
                }
            }
            if(elapsed>=12)finish();
        }
        void pursue(Player p){
            if(p==null){mob.getPathfinder().stopPathfinding();return;}
            Vector dir=p.getLocation().subtract(pos).toVector();
            double turn=atan2(dir.getX(),dir.getZ())-yaw;
            yaw+=clamp(atan2(sin(turn),cos(turn)),-.3,.3);
            double distance=dir.length();
            if(age>=rest&&cos(turn)>.96){
                if(age>=ready[1]&&distance<=jumpRange&&jumpSafe(p))begin(Move.leap,p);
                else if(age>=ready[2]&&distance<=reach)begin(Move.slash,p);
                else if(age>=ready[0]&&distance<=blade*.92)begin(Move.blade,p);
            }
            if(move==null&&age%5==0){
                if(distance>2.65)mob.getPathfinder().moveTo(p,rage?cfg("rage.speed-multiplier",1,3):1);
                else mob.getPathfinder().stopPathfinding();
            }
        }
        void animate(){
            float t=age-impact-(move==Move.leap?16:0);
            float charge=move==null?0:Motion.ease((age-impact+wind)/(float)wind)*(1-Motion.ease((t+4)/5));
            float strike=move==null?0:Motion.ease((t+4)/5)*(1-Motion.ease(t/12));
            rig.follow(pos,age,age<54||dead>26);
            rig.frame(yaw,age,stride,speed,adapt/16f,charge,strike,(float)sin(PI*flight/16),dead/40f,hurt/8f,
                    move==null?"":move.name(),rage);
        }
        boolean tick(){
            age++;
            if(dead>0){
                if(dead%2==0)world.spawnParticle(Particle.SQUID_INK,pos.clone().add(0,2,0),20,.65,1,.65,.035);
                if(++dead>=40){burst(1,0xFFBE33);return false;}
                animate();return true;
            }
            if(!mob.isValid()||mob.getWorld()!=world||rig.bones.values().stream().anyMatch(d->!d.isValid()))return false;
            double travel=mob.getLocation().distance(pos);
            speed+=.34f*((float)min(1,travel*4)-speed);stride+=travel*1.55;
            pos=mob.getLocation();hurt=max(0,hurt-1);adapt=max(0,adapt-1);
            var near=world.getNearbyPlayers(pos,max(48,range));
            if(age%10==1){
                for(Player p:bar.getPlayers())if(!near.contains(p))bar.removePlayer(p);
                for(Player p:near)if(!bar.getPlayers().contains(p))bar.addPlayer(p);
            }
            bar.setProgress(min(1,mob.getHealth()/hp));
            if(!rage&&mob.getHealth()<=hp*cfg("rage.threshold-percent",0,100)/100){
                rage=true;bar.setColor(BarColor.PURPLE);bar.setTitle("Махорага • ЯРОСТЬ");
                burst(3,0xBB55FF);sound("twixmaho:roar",1f);
                for(int i=0;i<3;i++)if(ready[i]>age)ready[i]=age+(int)((ready[i]-age)*cfg("rage.cooldown-multiplier",.1,1));
            }
            if(age==20)warn("Десять теней • Ритуал призыва");
            if(age==36||age==52)burst(3,0xFFF9D4);
            if(age==54)sound("twixmaho:roar",1f);
            if(age==Motion.INTRO)mob.setInvulnerable(false);
            if(age<Motion.INTRO&&age%2==0){
                world.spawnParticle(Particle.SQUID_INK,pos.clone().add(0,.22,0),18,1.12,.12,1.12,.016);
                ring(pos,2.5*Motion.ease(age/22f),PI,false);
            }
            if(speed>.3&&flight==0&&age%(rage?7:10)==0)sound("entity.iron_golem.step",rage?1f:.73f);
            if(rage&&age%4==0)world.spawnParticle(Particle.PORTAL,pos.clone().add(0,2,0),15,1,1,1,.3);
            if(age>=Motion.INTRO){
                List<Player> players=near.stream().filter(p->!p.isDead()&&(p.getGameMode()==GameMode.SURVIVAL||
                    p.getGameMode()==GameMode.ADVENTURE)&&p.getLocation().distanceSquared(pos)<=range*range).toList();
                if(move==null)pursue(players.stream().min(Comparator.comparingDouble(p->p.getLocation().distanceSquared(pos))).orElse(null));
                if(move!=null)action(players);
            }
            if(age%2==0)animate();
            return true;
        }
    }
}
