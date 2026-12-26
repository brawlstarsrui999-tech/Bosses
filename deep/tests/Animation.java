package twix.deep;

import static java.lang.Math.*;
import static twix.deep.Anatomy.smooth;
class Animation {
    public static void main(String[] args){
        for(int t=0;t<=300;t++){
            final int frame=t;
            double walk=smooth((t-22)/15.)*(1-smooth((t-109)/11.));
            double wind=smooth((t-120)/24.)*(1-smooth((t-144)/5.));
            double slam=smooth((t-144)/5.)*(1-smooth((t-149)/12.));
            double howl=smooth((t-161)/21.)*(1-smooth((t-191)/21.));
            double lift=smooth((t-210)/24.)*(1-smooth((t-248)/12.));
            int[] count={0};
            Anatomy.pose((id,mesh,j,len)->{
                assert j.p().isFinite()&&j.q().isFinite()&&len>.05;
                count[0]++;
                var p=j.p();var q=j.q();
                System.out.println(frame+" "+id+" "+mesh+" "+p.x+" "+p.y+" "+p.z+" "+q.x+" "+q.y+" "+q.z+" "+q.w+" "+len);
            },t,0,.215*t+.0011*t*t,walk,t/32.,max(0,(t-260)/40.),wind,slam,howl,lift,smooth((t-239)/7.),smooth((t-163)/19.),sin(t*.081)*.17,0);
            assert count[0]==25;
        }
    }
}
