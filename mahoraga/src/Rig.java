package twix.mahoraga;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.*;
import static java.lang.Math.*;

final class Rig extends Motion {
    final Map<String,ItemDisplay> bones = new HashMap<>();
    // Vanilla ItemDisplay applies a local 180-degree Y rotation after the display transform.
    // Compensate per mesh, leaving joint positions and attack direction in world space.
    private final Quaternionf correction;
    Rig(Location l,float offset){
        correction=new Quaternionf().rotateY(offset);
        for(String key:PARTS.split(" "))
            bones.put(key,display(l,key));
    }
    static void equip(ItemDisplay d,String key){
        ItemStack i=new ItemStack(Material.PAPER);
        i.editMeta(m->m.setItemModel(new NamespacedKey("twixmaho",key)));
        d.setItemStack(i);
    }
    static ItemDisplay display(Location at,String key){
        return at.getWorld().spawn(at.clone().setDirection(new org.bukkit.util.Vector(0,0,1)),ItemDisplay.class,d->{
            d.setPersistent(false);
            d.addScoreboardTag("twixmaho_part");
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setTeleportDuration(2);
            d.setInterpolationDuration(2);
            if(key.equals("wheel")||key.equals("seal")) d.setBrightness(new Display.Brightness(15,15));
            equip(d,key.equals("seal")||key.equals("pool")?key:key+"_shadow");
            d.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(.001f),new Quaternionf()));
        });
    }
    void clear(){bones.values().forEach(Entity::remove);}

    boolean dark=true;
    void follow(Location at,int age,boolean ink){
        Location base=at.clone();base.setYaw(0);base.setPitch(0);
        if(age>=INTRO){
            for(String part:List.of("pool","seal")){
                ItemDisplay d=bones.remove(part);
                if(d!=null)d.remove();
            }
        }
        for(var e:bones.entrySet()){
            ItemDisplay d=e.getValue();
            if(d.getLocation().distanceSquared(base)>.0001)d.teleport(base);
            if(ink!=dark&&!e.getKey().equals("pool")&&!e.getKey().equals("seal"))
                equip(d,e.getKey()+(ink?"_shadow":""));
        }
        dark=ink;
    }
    void pose(String k,Joint j,float scale){
        ItemDisplay d=bones.get(k);
        if(d==null)return;
        d.setTransformation(new Transformation(new Vector3f(j.pos()).mul(.125f),j.rot(),
                new Vector3f(2*scale),new Quaternionf(correction)));
        d.setInterpolationDelay(0);
    }
}
