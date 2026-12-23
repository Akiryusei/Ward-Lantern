package dev.wardlantern;

final class RepairTest {
    private static void check(boolean pass) {
        if (!pass) throw new AssertionError("repair regression");
    }
    static void run() {
        var p = new Repair.Progress(3,160);
        for (int i=0;i<159;i++) p=Repair.tick(p.wear(),p.remaining(),40,true);
        check(p.wear()==3 && p.remaining()==1);
        p=Repair.tick(p.wear(),p.remaining(),40,true);
        check(p.wear()==2 && p.remaining()==40);
        for (int i=0;i<19;i++) p=Repair.tick(p.wear(),p.remaining(),40,false);
        check(p.wear()==2 && p.remaining()==2);
        p=Repair.tick(p.wear(),p.remaining(),40,false);
        check(p.wear()==1 && p.remaining()==40);
        for (int i=0;i<20;i++) p=Repair.tick(p.wear(),p.remaining(),40,false);
        check(p.wear()==0 && p.remaining()==0);
        p=new Repair.Progress(2,160);
        for (int i=0;i<79;i++) p=Repair.tick(p.wear(),p.remaining(),40,false);
        check(p.wear()==2 && p.remaining()==2);
        p=Repair.tick(p.wear(),p.remaining(),40,false);
        check(p.wear()==1 && p.remaining()==40);
        var odd=Repair.tick(2,1,39,false);
        check(odd.wear()==1 && odd.remaining()==38);
        check(Repair.tick(2,1,1,false).wear()==0);
        check(!Repair.permitted(100,100,false,0));
        check(!Repair.permitted(199,198,true,200));
        check(Repair.permitted(200,199,true,200));
        check(Repair.permitted(301,300,false,0));
        System.out.println("PASS: repair credit continuity, exact 2x inactive, one credit window per tick, breach deadline");
    }
}
