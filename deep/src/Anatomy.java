package twix.deep;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import static java.lang.Math.*;

class Anatomy {
    record Joint(Vector3f p,Quaternionf q) {
        Joint at(double x,double y,double z,double pitch,double yaw,double roll) {
            return new Joint(new Vector3f((float)x,(float)y,(float)z).rotate(q).add(p),
                new Quaternionf(q).rotateYXZ((float)yaw,(float)pitch,(float)roll));
        }
        Joint at(double x,double y,double z){return at(x,y,z,0,0,0);}
    }
    interface Draw { void part(String id,String mesh,Joint j,float stretch); }
    static double smooth(double x){ x=clamp(x,0,1); return x*x*(3-2*x); }
    static void bone(Draw draw,String key,String model,Joint a,Joint b){
        Vector3f delta=new Vector3f(b.p).sub(a.p);
        float length=delta.length();
        Quaternionf q=new Quaternionf().rotationTo(new Vector3f(0,-1,0),delta.normalize());
        draw.part(key,model,new Joint(a.p,q),length/2);
    }
    static void pose(Draw d,int tick,double yaw,double stride,double run,double emerge,double die,
                     double wind,double hit,double howl,double grab,double split,double open,double turn,double wall){
        double breath=sin(tick*.12),rise=smooth(emerge),fall=smooth(die),rock=sin(stride)*run;
        double lift=2.42+.07*breath+.1*abs(rock)+.36*wind-.62*hit-1.54*fall;
        Joint ground=new Joint(new Vector3f(0,(float)(5.3*(rise-1)-2.9*smooth((die-.65)/.35)),0),
            new Quaternionf().rotateY((float)yaw));
        Joint body=ground.at(0,lift,0,.22*hit-.13*wind-.12*howl-.33*wall+.18*(1-rise),.035*rock,.045*rock+.52*fall);
        String state=open>.2?"1":"0";
        d.part("back","thorax"+state,body,1);
        d.part("tail","tail",body.at(0,-.06,-2.12,.11*sin(tick*.08),.18*sin(tick*.09)+.14*rock,0),1);
        Joint head=body.at(0,-.1,2.02,-.09*breath-.19*howl+.16*hit,.075*sin(tick*.062)+turn,.055*sin(tick*.087));
        d.part("face","hood"+state,head,1);
        d.part("jaw","jaw",head.at(0,-.49,.05,.21+.06*breath+.52*howl+.18*grab+.23*fall,0,0),1);
        d.part("pulse","heart",body.at(0,1.16+.06*sin(tick*.31),1.99+.29*open,-.24,0,0),1);
        for(int s:new int[]{-1,1}){
            d.part("rib"+s,"rib",body.at(s*(.31+.58*open),1,2.52,0,s<0?PI:0,-s*(.08+.44*open)),1);
            for(int i=0;i<3;i++){
                int row=1-i;
                String key=s+"_"+i;
                double phase=stride+(s==1?PI:0)+i*PI;
                double step=sin(phase)*run,up=max(0,cos(phase))*run;
                double attack=i==0?wind:0,hold=i==0?grab:0;
                Joint hip=body.at(1.04*s,.19,1.51*row);
                Joint knee=ground.at(s*(2.89-.41*abs(row)+.26*step+.66*fall-.41*hold),
                    lift+1.04+.37*up+.69*attack-.57*hit-.7*fall,2.42*row+.41*step+.46*hold);
                double fx=3.76-.74*abs(row)+.27*step;
                Joint foot=ground.at(s*(fx*(1-hold)+hold*(.49+2.72*split)+.49*fall),
                    .46+.77*up+1.78*attack+hold*(2.13+.43*split)+wall*row,3.17*row+.96*step+hold*1.06+.45*attack);
                bone(d,key+"a","femur",knee,hip);
                bone(d,key+"b","tibia",knee,foot);
                d.part(key+"c","foot",foot.at(0,0,0,-.62*hold,.83*s*(1-row),s*.29*attack),1);
            }
        }
    }
}
