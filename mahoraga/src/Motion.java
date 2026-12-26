package twix.mahoraga;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import static java.lang.Math.*;

/** Right-handed local skeleton in eighths of a block. Forward = +Z. */
abstract class Motion {
    static final int INTRO=88;
    static final String PARTS="torso belt tie head jaw wheel uppera lowera upperb lowerb tail0 tail1 tail2 tail3 tail4 tail5 arma armb forea foreb fista fistb thigha thighb calfa calfb foota footb seal pool";
    static float ease(float t){
        t=clamp(t,0f,1f);return t*t*(3-2*t);
    }
    static float wave(float t){return (float)sin(t);}
    record Joint(Vector3f pos,Quaternionf rot){
        Joint at(float x,float y,float z,float pitch,float yaw,float roll){
            return new Joint(new Vector3f(x,y,z).rotate(rot).add(pos),new Quaternionf(rot).rotateYXZ(yaw,pitch,roll));
        }
    }
    abstract void pose(String name,Joint j,float scale);
    float size,spin;
    boolean shadow;
    void draw(String k,Joint j){pose(k,j,size);}
    void frame(float yaw,int age,float stride,float speed,float adapt,float charge,float strike,
               float leap,float death,float hurt,String move,boolean rage){
        float open=ease((age-12)/36f),unfold=ease((age-18)/19f),settle=ease((age-44)/32f);
        float flare=unfold-settle,fall=ease(death*1.45f),sink=ease((death-.5f)*2);
        float breath=wave(age*(rage?.162f:.097f)),run=speed*speed;
        boolean jump=move.equals("leap"),cut=move.equals("slash");
        float sweep=jump?0:charge-strike, crouch=jump?charge*(1-leap)+strike:0;
        shadow=age<54||death>.66f;
        size=.003f+.997f*ease((age-9)/11f);
        Joint origin=new Joint(new Vector3f(),new Quaternionf().rotateY(yaw));
        if(age<=INTRO){
            pose("pool",origin.at(0,.42f,0,0,age*.019f,0),.001f+2.3f*ease(age/16f)*(1-settle));
            pose("seal",origin.at(0,24,-9,1.48f,0,0).at(0,0,0,0,age*.023f,0),.001f+3.19f*ease((age-8)/18f)*(1-ease((age-47)/14f)));
        }
        Joint root=origin.at(0,-48*(1-open)-46*sink,0,0,0,0);
        float walk=wave(stride)*speed;
        float hips=22-1.63f*walk*walk-4*crouch-8*fall;
        Joint belt=root.at(0,hips,0,0,-.16f*walk,0);
        draw("belt",belt);
        draw("tie",belt.at(0,0,4.5f,-.15f-.37f*speed+.1f*breath,.17f*walk,.11f*breath));
        float bend=.025f+.24f*(1-settle)+.3f*run+.32f*crouch+.94f*fall-.18f*hurt-.17f*adapt;
        Joint torso=root.at(0,hips+5+.21f*breath,0,bend,.22f*walk-.43f*sweep,.1f*hurt+.12f*strike);
        draw("torso",torso);
        Joint head=torso.at(0,10.85f+.85f*flare,2.15f,.075f-.53f*bend+.08f*(1-settle)-.19f*adapt+.06f*breath,+.33f*sweep-.16f*walk,.04f*breath);
        draw("head",head);
        draw("jaw",head.at(0,-1.58f,.12f,.03f+.2f*strike+.42f*adapt+.42f*flare+.22f*fall,0,0));
        // A travelling wave, attenuated at the skull and strongest at the tip.
        Joint tail=head.at(0,1,-2,0,0,0);
        for(int i=0;i<6;i++){
            tail=tail.at(0,0,i==0?0:-3.75f,(i==0?-.18f:i<3?-.11f:.27f)+.095f*wave(age*.13f-i*.74f),
                    .17f*wave(age*.095f-i*.49f)+.07f*walk,0);
            draw("tail"+i,tail);
        }
        spin+=.022f+.185f*adapt;
        pose("wheel",root.at(0,44.35f+1.5f*flare+.34f*breath+adapt-9*fall,1,.055f-.16f*flare,spin,fall*.65f),size*(1+adapt*.12f));
        for(int s:new int[]{-1,1}){
            boolean sword=s<0;
            String k=sword?"a":"b";
            float feather=.05f*wave(age*.122f)+adapt*.2f;
            float spread=1+1.12f*flare;
            pose("upper"+k,head.at(1.06f*s,.94f,3.21f,0,s*.16f,s*(.51f+feather-.40f*flare+1.05f*(1-unfold))),size*spread);
            pose("lower"+k,head.at(1.16f*s,.18f,3.15f,0,s*.28f,s*(-.123f-feather-.26f*flare-1.2f*(1-unfold))),size*spread);
            float lift=sword?(cut?2.05f:1.43f)*charge+1.21f*strike:.46f*charge+.24f*strike;
            float across=sword?(-1.05f*charge+.58f*strike):-.42f*strike;
            Joint arm=torso.at(8.78f*s,5.45f,0,-.04f+.57f*s*walk-lift-leap*1.8f,across,
                s*(.17f+.48f*adapt+.26f*flare+.37f*charge+.16f*fall));
            draw("arm"+k,arm);
            Joint fore=arm.at(0,-7.5f,0,-.34f-.73f*run-.48f*charge-.38f*adapt,0,-s*.17f);
            draw("fore"+k,fore);
            draw("fist"+k,fore.at(0,-7.2f,0,-.12f*strike,0,.09f*breath));
            float knee=.54f*crouch+.81f*fall+.48f*leap;
            float hip=-.50f*walk*s-knee+.37f*s*leap;
            float flex=2*knee+.64f*max(0,s*wave(stride+1.3f))*speed;
            Joint thigh=belt.at(3.1f*s,-.35f,0,hip,0,.062f*s);
            draw("thigh"+k,thigh);
            Joint calf=thigh.at(0,-11,0,flex,0,-.05f*s);
            draw("calf"+k,calf);
            draw("foot"+k,calf.at(0,-8.8f,0,-hip-flex+.29f*leap,.12f*s,0));
        }
    }
}
