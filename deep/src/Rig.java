package twix.deep;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.*;
import java.util.HashMap;

class Rig implements Anatomy.Draw {
    final HashMap<String,ItemDisplay> parts=new HashMap<>();
    final HashMap<String,String> models=new HashMap<>();
    final float scale;
    Location base;
    Rig(double scale){this.scale=(float)scale;}
    static ItemDisplay make(Location at){
        return at.getWorld().spawn(at,ItemDisplay.class,d->{
            d.setPersistent(false);
            d.addScoreboardTag("twixdeep_part");
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setInterpolationDuration(2);
            d.setTeleportDuration(2);
            d.setViewRange(2);
            d.setBrightness(new Display.Brightness(10,7));
        });
    }
    static void equip(ItemDisplay d,String model){
        ItemStack item=new ItemStack(Material.PAPER);
        item.editMeta(meta->meta.setItemModel(new NamespacedKey("twixdeep",model)));
        d.setItemStack(item);
    }
    public void part(String id,String model,Anatomy.Joint joint,float stretch){
        ItemDisplay d=parts.computeIfAbsent(id,k->make(base));
        if(!model.equals(models.put(id,model))){
            equip(d,model);
            if(id.equals("pulse"))d.setBrightness(new Display.Brightness(15,15));
        }
        if(d.getLocation().distanceSquared(base)>.0001)d.teleport(base);
        d.setTransformation(new Transformation(new Vector3f(joint.p()).mul(scale),joint.q(),
            new Vector3f(2,2*stretch,2).mul(scale),new Quaternionf().rotateY((float)java.lang.Math.PI)));
        d.setInterpolationDelay(0);
    }
    void clear(){parts.values().forEach(Entity::remove);parts.clear();}
}
