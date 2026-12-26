package twix.mahoraga;
public class Check {
    public static void main(String[] args) {
        Adaptation a=new Adaptation();
        for(int i=1;i<=15;i++){
            assert a.resistance("blade",i)==Math.min(60,15*((i-1)/3));
            assert a.received("blade",i)==(i<=12&&i%3==0?i*5:0);
            assert a.landedHit()==(i%3==0);
        }
        for(int i=0;i<5;i++)a.received("arrow",1000+i);
        assert a.resistance("blade",30011)==60;
        assert a.resistance("blade",30012)==0;
        assert a.resistance("arrow",30012)==15;
        assert a.received("arrow",31002)==0;
        assert a.resistance("arrow",31002)==0;
        System.out.println("PASS");
    }
}
