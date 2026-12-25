package voidboss;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.*;
import static java.lang.Math.*;

final class Rig {
    final Map<String,ItemDisplay> bones = new HashMap<>();
    // Vanilla ItemDisplay applies a local 180-degree Y rotation after the display transform.
    // Compensate per mesh, leaving joint positions and attack direction in world space.
    private final Quaternionf correction;
    Rig(Location l,float offset){
        correction=new Quaternionf().rotateY(offset);
        for(String key:"body head heart arma armb handa handb lega legb".split(" "))
            bones.put(key,display(l,key));
    }
    static void equip(ItemDisplay d,String key){
        ItemStack i=new ItemStack(Material.PAPER);
        i.editMeta(m->m.setItemModel(new NamespacedKey("souleater",key)));
        d.setItemStack(i);
    }
    static ItemDisplay display(Location at,String key){
        return at.getWorld().spawn(at.clone().setDirection(new org.bukkit.util.Vector(0,0,1)),ItemDisplay.class,d->{
            d.setPersistent(false);
            d.addScoreboardTag("souleater_part");
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setTeleportDuration(2);
            d.setInterpolationDuration(2);
            if(key.equals("heart")||key.equals("soul")) d.setBrightness(new Display.Brightness(15,15));
            equip(d,key);
        });
    }
    void rage(){
        bones.forEach((k,d)->{
            equip(d,k+"_rage");
            d.setBrightness(new Display.Brightness(15,15));
        });
    }
    void clear(){bones.values().forEach(Entity::remove);}
    static float smooth(float t){
        t=clamp(t,0f,1f);
        return t*t*(3-2*t);
    }
    record Joint(Vector3f pos, Quaternionf rot){
        Joint child(float x,float y,float z,float pitch,float yaw,float roll){
            return new Joint(new Vector3f(x,y,z).rotate(rot).add(pos),new Quaternionf(rot).rotateYXZ(yaw,pitch,roll));
        }
    }
    float scale;
    void pose(String k, Joint j,float factor){
        ItemDisplay d=bones.get(k);
        d.setTransformation(new Transformation(new Vector3f(j.pos).mul(scale/8),j.rot,
            new Vector3f(2*scale*factor),new Quaternionf(correction)));
        d.setInterpolationDelay(0);
    }
    void animate(Location base,float yaw,int age,float step,float speed,float pain,float feed,
                 float claw,float slam,float strike,float death){
        base=base.clone(); base.setYaw(0);base.setPitch(0);
        for(ItemDisplay d:bones.values()) if(d.getLocation().distanceSquared(base)>.0001)d.teleport(base);
        float breath=(float)sin(age*.12),fall=smooth(death);
        scale=.04f+.96f*smooth(age/38f)*(1-smooth((death-.45f)/.55f));
        Joint root=new Joint(new Vector3f(0,0,0),new Quaternionf().rotateY(yaw));
        Joint chest=root.child(0,23+.47f*breath-5*fall-3*strike,0,
            .05f-.2f*pain+.78f*fall-.12f*slam+.36f*strike,-.48f*claw,0);
        pose("body",chest,1);
        pose("head",chest.child(0,10,1,.13f+.05f*breath-.36f*feed,.22f*claw,.12f*pain),1);
        pose("heart",chest.child(0,2,7.6f,0,0,age*.026f),1+.09f*(float)sin(age*.27)+.48f*feed);
        for(int s:new int[]{-1,1}){
            String id=s<0?"a":"b";
            float stride=s*speed*(float)sin(step);
            pose("leg"+id,root.child(3.55f*s,13,0,.52f*stride+.6f*fall,0,.05f*s),1);
            float lift=claw*(s==1?1.7f:.6f)+2.55f*slam+.78f*feed;
            Joint arm=chest.child(10*s,5,0,.28f*stride-lift-.23f*strike,
                s*(.6f*claw-.9f*strike),s*(.19f+.05f*breath+.42f*feed+.25f*pain));
            pose("arm"+id,arm,1);
            pose("hand"+id,arm.child(0,-8,0,-.26f-.48f*claw-.35f*feed-.25f*slam,0,-s*.13f),1);
        }
    }
}
