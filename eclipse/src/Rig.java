package twix.eclipse;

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
        for(String key:"body head halo arma armb handa handb lega legb cloak".split(" "))
            bones.put(key,display(l,key));
    }
    static void equip(ItemDisplay d,String key){
        ItemStack i=new ItemStack(Material.PAPER);
        i.editMeta(m->m.setItemModel(new NamespacedKey("twixeclipse",key)));
        d.setItemStack(i);
    }
    static ItemDisplay display(Location at,String key){
        return at.getWorld().spawn(at.clone().setDirection(new org.bukkit.util.Vector(0,0,1)),ItemDisplay.class,d->{
            d.setPersistent(false);
            d.addScoreboardTag("twixeclipse_part");
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setTeleportDuration(2);
            d.setInterpolationDuration(2);
            if(key.equals("halo")) d.setBrightness(new Display.Brightness(15,15));
            equip(d,key);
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
    float spin;
    void animate(Location origin,float yaw,int age,float stride,float speed,float adapt,
                 float charge,float strike,float leap,float death,float hurt){
        Location base=origin.clone(); base.setPitch(0);base.setYaw(0);
        for(ItemDisplay d:bones.values())if(d.getLocation().distanceSquared(base)>.0001)d.teleport(base);
        float rise=smooth(age/36f), fall=smooth(death);
        scale=.02f+.98f*rise*(1-smooth((death-.55f)/.45f));
        float breath=.38f*(float)sin(age*.12);
        spin+=.038f+.37f*adapt;
        Joint root=new Joint(new Vector3f(),new Quaternionf().rotateY(yaw));
        Joint torso=root.child(0,22+breath-5*fall-2*strike,0,.06f+.15f*speed+.84f*fall-.2f*hurt+.25f*strike,
            -.68f*charge+.88f*strike,.12f*hurt);
        pose("body",torso,1);
        pose("head",torso.child(0,10,1,.08f-.3f*adapt,.45f*charge-.55f*strike,0),1);
        pose("cloak",torso.child(0,5,-4,.2f+speed*.55f+breath*.14f,0,0),1);
        pose("halo",root.child(0,41+breath+adapt*2-8*fall,0,.18f,spin,0),1+.19f*adapt);
        for(int sign:new int[]{-1,1}){
            String id=sign<0?"a":"b";
            float swing=sign*speed*(float)sin(stride);
            pose("leg"+id,root.child(sign*3.45f,13+max(0,-swing)*1.6f,0,.67f*swing+.7f*sign*leap+.4f*fall,0,.05f*sign),1);
            boolean weapon=sign>0;
            Joint upper=torso.child(sign*10,5,0,.47f*swing-(weapon?1.45f:.5f)*charge-1.2f*strike-1.65f*leap,
                weapon?.65f*charge-1.4f*strike:0,sign*(.17f+.45f*adapt+.5f*charge));
            pose("arm"+id,upper,1);
            pose("hand"+id,upper.child(0,-7,0,-.34f-.42f*speed-.35f*charge,0,-.14f*sign),1);
        }
    }
}
