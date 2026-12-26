package twix.deep;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.*;
import org.bukkit.entity.*;
import org.bukkit.potion.*;
import org.bukkit.util.Vector;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.*;
import static java.lang.Math.*;

final class Fight {
    final DeepHorror plugin;
    final World world;
    final Location home;
    final Slime mob;
    final Rig rig;
    final double maxHp,factor,scale;
    final BossBar bar=Bukkit.createBossBar("...",BarColor.PURPLE,BarStyle.SEGMENTED_10);
    final Map<UUID,Double> damage=new LinkedHashMap<>();
    final Map<UUID,String> names=new HashMap<>();
    final Map<String,Integer> ready=new HashMap<>();
    final List<Location> marks=new ArrayList<>();
    final List<ItemDisplay> spikes=new ArrayList<>();
    final List<Player> players=new ArrayList<>();
    final Queue<ResolvableProfile> meals=new ArrayDeque<>();
    final List<Set<UUID>> waves=new ArrayList<>();
    final String[] cycle={"rift","scream","hunt","curse"};
    Location pos,origin;
    Mannequin dummy;
    int lastNoise,age,dead,phase=1,transition,clock,next,idx,biteAt,noiseUntil,finish,openAt;
    boolean attacking,torn;
    String action="";
    Player heard;
    double yaw,stride,run,wind,hit,howl,turn,wall,grab,split;
    double n(String k){return max(0,plugin.getConfig().getDouble(k));}
    int t(String k){return max(1,(int)n(k));}
    int cd(String k){return max(1,(int)(t(k+".cooldown")*n("phases."+phase+".cooldown")));}
    Fight(DeepHorror plugin,Location at){
        this.plugin=plugin;world=at.getWorld();home=at.clone();pos=at.clone();
        maxHp=max(1,n("max-hp"));factor=min(1,1000/maxHp);
        scale=clamp(n("model-scale"),.3,3);
        rig=new Rig(scale);
        mob=world.spawn(at,Slime.class,m->{
            m.setSize(6);m.setCustomName(plugin.msg("name"));m.setCustomNameVisible(false);m.setAware(false);m.setSilent(true);m.setInvisible(true);
            m.setPersistent(false);m.setRemoveWhenFarAway(false);m.setCollidable(false);
            m.addScoreboardTag("twixdeep_boss");
            m.getAttribute(Attribute.SCALE).setBaseValue(scale);
            m.getAttribute(Attribute.MAX_HEALTH).setBaseValue(maxHp*factor);
            m.getAttribute(Attribute.KNOCKBACK_RESISTANCE).setBaseValue(1);
            m.getAttribute(Attribute.ARMOR).setBaseValue(0);
            m.setHealth(maxHp*factor);
        });
        next=t("spawn-ticks")+t("rest");sound("spawn");
    }
    void sound(String id){
        List<String> s=plugin.getConfig().getStringList("sounds."+id);
        if(s.size()==3)world.playSound(pos,s.get(0),SoundCategory.HOSTILE,Float.parseFloat(s.get(1)),Float.parseFloat(s.get(2)));
    }
    boolean eligible(Player p){
        return p.isOnline()&&!p.isDead()&&p.getWorld()==world&&(p.getGameMode()==GameMode.SURVIVAL||p.getGameMode()==GameMode.ADVENTURE)
            &&home.distanceSquared(p.getLocation())<=pow(n("arena"),2);
    }
    void noise(Player p){
        if(action.equals("hunt")&&eligible(p)&&pos.distance(p.getLocation())<=n("hunt.radius")){
            heard=p;lastNoise=age;noiseUntil=age+max(2,t("hunt.memory")/(p.isSneaking()?4:1));
        }
    }
    void warn(String str){for(Player p:players)p.sendActionBar(str);}
    void dust(Location at,int color,float size){
        world.spawnParticle(Particle.DUST,at,1,0,0,0,0,new Particle.DustOptions(Color.fromRGB(color),size));
    }
    void ring(Location center,double r,int color){
        int count=min(160,18+(int)(r*8));
        for(int i=0;i<count;i++){
            double a=2*PI*i/count;
            dust(center.clone().add(r*cos(a),.17,r*sin(a)),color,1.35f);
        }
    }
    Vector forward(){return new Vector(sin(yaw),0,cos(yaw));}
    void hurt(Player p,String key){
        if(!eligible(p))return;
        attacking=true;
        try{p.damage(n(key+".damage"),mob);}finally{attacking=false;}
    }
    void eat(Player victim){
        meals.add(ResolvableProfile.resolvableProfile(victim.getPlayerProfile()));
        mob.setHealth(min(maxHp*factor,mob.getHealth()+maxHp*factor*n("finish.heal")));
    }
    void finishTick(){
        if(finish==0){
            sound("finish");warn(plugin.msg("finish"));
            ResolvableProfile profile=meals.remove();
            dummy=world.spawn(pos.clone().add(forward().multiply(4.2*scale)),Mannequin.class,m->{
                m.setProfile(profile);m.setGravity(false);m.setImmovable(true);m.setInvulnerable(true);m.setCanPickupItems(false);
                m.setSilent(true);m.setCollidable(false);m.setPersistent(false);m.setDescription(null);
                m.addScoreboardTag("twixdeep_part");
            });
            torn=false;
        }
        int duration=clamp(t("finish.duration"),40,60);
        double u=++finish/(double)duration;
        grab=Anatomy.smooth(u/.48)*(1-Anatomy.smooth((u-.75)/.25));
        split=Anatomy.smooth((u-.57)/.13);
        Location l=pos.clone().add(forward().multiply(4.23*scale)).add(0,1.88*grab*scale,0);
        l.setDirection(forward().multiply(-1));
        if(!torn){
            dummy.teleport(l);
            if(u>=.64){
                dummy.remove();dummy=null;torn=true;howl=1;sound("tear");
                for(int i=0;i<64;i++)dust(l.clone().add(Math.random()*2-1,.35+Math.random(),Math.random()-.5),0xd42445,1.55f);
            }
        }
        if(finish>=duration){finish=0;next=age+t("rest");}
    }
    void stopAttack(){
        marks.clear();waves.clear();spikes.forEach(Entity::remove);spikes.clear();
        action="";heard=null;wind=0;clock=0;
    }
    void close(){
        stopAttack();bar.removeAll();rig.clear();
        if(dummy!=null)dummy.remove();
        if(mob.isValid())mob.remove();
    }
    void win(){
        if(dead>0)return;
        dead=1;stopAttack();bar.removeAll();
        if(dummy!=null)dummy.remove();
        sound("death");
        UUID id=mob.getUniqueId();
        Bukkit.broadcastMessage(plugin.msg("victory"));
        int rank=0;
        var sorted=new ArrayList<>(damage.entrySet());
        sorted.sort(Map.Entry.<UUID,Double>comparingByValue().reversed());
        for(var e:sorted){
            String name=names.get(e.getKey());rank++;
            Bukkit.broadcastMessage(plugin.msg("rank","name",name,"place",rank,"damage",String.format(Locale.ROOT,"%.2f",e.getValue())));
            if(rank==1)Bukkit.broadcastMessage(plugin.msg("winner","name",name));
            plugin.rewards.enqueue(id,e.getKey(),rank);
        }
        plugin.rewards.commit();
    }
    void phase(int to){
        phase=to;transition=t("transition");sound("phase");
        if(to==3)openAt=age;
        warn(plugin.msg("phase","phase",phase,"state",plugin.msg(to==2?"climb":"broken")));
        ready.replaceAll((k,v)->age+max(0,v-age)*2/3);
        next=min(next,age+transition);
    }
    void start(String k){
        action=k;clock=0;origin=pos.clone();warn(plugin.msg(k));sound(k);
        ready.put(k,age+cd(k));
        if(k.equals("curse"))for(Player p:players){
            Location mark=p.getLocation();
            var trace=world.rayTraceBlocks(mark.clone().add(0,.35,0),new Vector(0,-1,0),8,FluidCollisionMode.NEVER,true);
            if(trace!=null)mark.setY(trace.getHitPosition().getY());
            marks.add(mark);
        }
        if(k.equals("scream"))for(Player p:players)
            p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS,t("scream.delay")+15,0,false,false));
        if(k.equals("rift"))for(int i=0;i<min(8,t("rift.waves"));i++)waves.add(new HashSet<>());
    }
    void end(){
        boolean bite=action.equals("bite");
        stopAttack();
        if(!bite)next=age+max(1,(int)(t("rest")*n("phases."+phase+".cooldown")));
    }
    void rift(int elapsed){
        int duration=t("rift.duration"),gap=t("rift.interval");
        for(int i=0;i<waves.size();i++){
            int a=elapsed-i*gap;
            if(a<0||a>duration)continue;
            if(a==0){hit=1;sound("impact");}
            double step=n("rift.radius")/duration,r=step*a;
            ring(origin,r,0x39e0d3);
            for(Player p:players){
                Vector v=p.getLocation().subtract(origin).toVector();
                if(abs(v.setY(0).length()-r)<=max(.38,step*.55)&&waves.get(i).add(p.getUniqueId())
                    &&p.getY()>=origin.getY()-1&&p.getY()-origin.getY()<n("rift.jump"))hurt(p,"rift");
            }
        }
        if(elapsed>=duration+(waves.size()-1)*gap)end();
    }
    void scream(){
        sound("blast");howl=1;
        Location from=pos.clone().add(0,2.6*scale,0);
        world.spawnParticle(Particle.SONIC_BOOM,from,1);
        for(Player p:players){
            Vector delta=p.getEyeLocation().subtract(from).toVector();
            double len=delta.length();
            if(len>n("scream.radius"))continue;
            if(len>.01&&world.rayTraceBlocks(from,delta.clone().normalize(),len,FluidCollisionMode.NEVER,true)!=null)continue;
            for(int i=1;i<len;i+=2)world.spawnParticle(Particle.SONIC_BOOM,from.clone().add(delta.clone().multiply(i/len)),1);
            hurt(p,"scream");
        }
        end();
    }
    void curse(int elapsed){
        double r=n("curse.radius");
        if(elapsed<0){
            if(clock%3==1)for(Location l:marks)ring(l,r,0xdc4bff);
            return;
        }
        if(elapsed==0){
            sound("spike");
            for(Location l:marks)for(int i=0;i<5;i++){
                Location p=l.clone().add(i==0?0:cos(i*PI/2)*r*.59,-2.75,i==0?0:sin(i*PI/2)*r*.59);
                p.setYaw(0);p.setPitch(0);
                ItemDisplay d=Rig.make(p);
                Rig.equip(d,"spike");
                d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(),new org.joml.Quaternionf(),
                    new org.joml.Vector3f(2),new org.joml.Quaternionf()));
                d.setTeleportDuration(4);spikes.add(d);
            }
            for(Player p:players)for(Location l:marks){
                Vector v=p.getLocation().subtract(l).toVector();
                if(abs(v.getY())<2.7&&v.setY(0).length()<=r){hurt(p,"curse");break;}
            }
        }
        if(elapsed==1)for(var d:spikes)d.teleport(d.getLocation().add(0,2.75,0));
        if(elapsed>=t("curse.duration"))end();
    }
    void attack(){
        int delay=t(action+".delay"),elapsed=++clock-delay;
        if(elapsed<0)wind=Anatomy.smooth((double)clock/delay);
        else wind*=.68;
        switch(action){
            case "rift" -> {if(elapsed>=0)rift(elapsed);}
            case "scream" -> {
                howl=wind;
                if(elapsed>=0)scream();
                else if(clock%5==0)world.spawnParticle(Particle.REVERSE_PORTAL,pos.clone().add(0,2.5,0),36,1,1,1,.12);
            }
            case "curse" -> curse(elapsed);
            case "bite" -> {howl=wind;if(elapsed>=0){bite("bite");end();}}
        }
    }
    void bite(String key){
        hit=1;
        for(Player p:players){
            Vector v=p.getLocation().subtract(pos).toVector();
            if(v.length()<=scale*n("bite.radius")&&v.dot(forward())>=0&&mob.hasLineOfSight(p))hurt(p,key);
        }
    }
    void brain(){
        if(!action.isEmpty()&&!action.equals("hunt")){attack();return;}
        boolean hunt=action.equals("hunt");
        if(hunt&&clock%45==44)sound("hunt");
        if(hunt&&++clock>=t("hunt.duration")){end();return;}
        if(!hunt&&age>=next&&!players.isEmpty()){
            for(int j=0;j<cycle.length;j++){
                String k=cycle[idx++%cycle.length];
                if(ready.getOrDefault(k,0)<=age){start(k);return;}
            }
        }
        Player p=hunt?(age<=noiseUntil&&heard!=null&&eligible(heard)?heard:null):
            players.stream().min(Comparator.comparingDouble(a->a.getLocation().distanceSquared(pos))).orElse(null);
        if(hunt&&p!=null&&p.isSneaking()&&age>lastNoise+5){
            heard=null;p=null;
        }
        if(hunt&&p==null){yaw+=sin(age*.15)*.033;return;}
        Location target=p==null?home:p.getLocation();
        Vector delta=target.clone().subtract(pos).toVector();
        double dist=delta.length(),dy=delta.getY();
        if(p==null&&dist<1)return;
        double a=atan2(delta.getX(),delta.getZ())-yaw;
        turn=clamp(atan2(sin(a),cos(a)),-.33,.33);
        yaw+=clamp(turn,-.14*phase,.14*phase);
        if(p!=null&&dist<scale*n("bite.radius")&&abs(turn)<.3&&mob.hasLineOfSight(p)){
            if(hunt){
                if(age>=biteAt){biteAt=age+cd("bite");sound("bite");bite("hunt");}
            }else if(ready.getOrDefault("bite",0)<=age)start("bite");
            if(dist<scale*3.45||!action.isEmpty())return;
        }
        Vector dir=delta.setY(0);
        if(dir.lengthSquared()<.001)return;
        dir.normalize();
        Vector velocity=dir.clone().multiply(n("phases."+phase+".speed")*(hunt?n("hunt.speed"):1));
        double y=mob.getVelocity().getY();
        Location probe=pos.clone().add(dir.clone().multiply(mob.getWidth()*.57+.25));
        boolean obstacle=!probe.clone().add(0,.35,0).getBlock().isPassable()||!probe.clone().add(0,1.2,0).getBlock().isPassable();
        if(phase>=2&&obstacle&&(dy>0||dist>3)){y=n("climb-speed");wall=1;}
        else if(obstacle&&mob.isOnGround())y=.43;
        if(pos.distanceSquared(home)>pow(n("arena")+2,2)){
            mob.teleport(home);mob.setVelocity(new Vector());return;
        }
        mob.setVelocity(velocity.setY(y));
    }
    boolean tick(){
        age++;
        if(dead>0){
            dead++;
            world.spawnParticle(Particle.SCULK_SOUL,pos.clone().add(0,1,0),5,1.6,.75,2,.04);
            if(dead>t("death-ticks"))return false;
        }else{
            if(!mob.isValid())return false;
            Location l=mob.getLocation();l.setYaw(0);l.setPitch(0);
            double travel=l.toVector().subtract(pos.toVector()).setY(0).length();
            pos=l;
            run+=(min(1,travel/.16)-run)*.33;
            double old=stride;stride+=travel*1.54/scale;
            if((int)(stride/PI)!=(int)(old/PI))sound("step");
            players.clear();
            for(Player p:world.getPlayers())if(eligible(p))players.add(p);
            for(Player p:bar.getPlayers())if(!players.contains(p))bar.removePlayer(p);
            for(Player p:players)if(!bar.getPlayers().contains(p))bar.addPlayer(p);
            double hp=mob.getHealth()/factor;
            double frac=clamp(hp/maxHp,0,1);
            if(phase<3&&frac<n("phase3"))phase(3);
            else if(phase==1&&frac<=n("phase2"))phase(2);
            bar.setProgress(frac);
            bar.setTitle(plugin.msg("bar","phase",phase,"hp",(long)ceil(hp),"max",(long)maxHp));
            if(age%100==0&&action.isEmpty())sound("idle");
            if(age<t("spawn-ticks")&&age%3==0){
                ring(pos,scale*(1+3.3*age/t("spawn-ticks")),0x126863);
                world.spawnParticle(Particle.BLOCK,pos,26,1.7,.4,1.7,.08,Material.SCULK.createBlockData());
            }
            if(age<t("spawn-ticks")||phase==3||transition>0)
                world.spawnParticle(Particle.SCULK_SOUL,pos,3,1.6,.34,1.6,.05);
            hit*=.83;howl*=.89;turn*=.86;wall*=.84;
            if(finish>0||!meals.isEmpty()){
                if(finish==0)stopAttack();
                finishTick();
            }else if(transition>0&&action.isEmpty()){
                howl=sin(PI*transition--/t("transition"));
            }else if(age>=t("spawn-ticks"))brain();
        }
        if(age%2==0||age==1){
            rig.base=pos;
            Anatomy.pose(rig,age,yaw,stride,run,(double)age/t("spawn-ticks"),(double)dead/t("death-ticks"),
                wind,hit,howl,grab,split,phase==3?Anatomy.smooth((age-openAt)/18.0):0,turn,wall);
        }
        return true;
    }
}
