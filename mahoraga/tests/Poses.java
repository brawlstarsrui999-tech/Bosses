package twix.mahoraga;
import org.joml.Vector3f;
import java.util.Locale;

/** Export the actual rig transforms for checking dimensions, timing and offline rendering. */
class Poses extends Motion {
    int age;
    void pose(String name,Joint j,float scale){
        Vector3f v=j.pos();
        var q=j.rot();
        System.out.printf(Locale.ROOT,"%d %s %.5f %.5f %.5f %.6f %.6f %.6f %.6f %.4f%n",age,name,v.x,v.y,v.z,q.x,q.y,q.z,q.w,scale);
    }
    void run(){
        float stride=0;
        for(age=0;age<=320;age+=2){
            float speed=ease((age-110)/18f)*(1-ease((age-171)/16f));
            float charge=ease((age-188)/22f)*(1-ease((age-209)/6f));
            float strike=ease((age-209)/6f)*(1-ease((age-215)/12f));
            float adapt=ease((age-236)/4f)*(1-ease((age-240)/16f));
            stride+=speed*.61f;
            frame(0,age,stride,speed,adapt,charge,strike,0,ease((age-280)/40f),0,"blade",false);
        }
    }
    public static void main(String[] args){new Poses().run();}
}
