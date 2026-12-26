package twix.deep;
import org.joml.Vector3f;
public class Pose {
 public static void main(String[] args){
    for(int i=0;i<=120;i++){
        int frame=i;
        double t=i/120.;
        int[] count={0};
        Anatomy.pose((id,mesh,joint,len)->{
            assert joint.p().isFinite()&&joint.q().isFinite()&&len>0&&Float.isFinite(len);
            count[0]++;
            if(frame==0||frame==60){
                var q=joint.q();var p=joint.p();
                System.out.println(frame+" "+mesh+" "+p.x+" "+p.y+" "+p.z+" "+q.x+" "+q.y+" "+q.z+" "+q.w+" "+len);
            }
        },i,0,i*.21,Math.sin(t*Math.PI),1,Math.max(0,t*4-3),Math.sin(t*Math.PI),0,t,0,0,t>.4?1:0,0,0);
        assert count[0]==25;
    }
 }
}
