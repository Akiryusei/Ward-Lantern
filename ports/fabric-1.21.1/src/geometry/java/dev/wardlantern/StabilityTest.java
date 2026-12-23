package dev.wardlantern;

import io.netty.buffer.Unpooled;
import net.minecraft.world.phys.Vec3;
import static dev.wardlantern.RequestRules.*;
import static dev.wardlantern.Zone.Shape.*;

final class StabilityTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    static void run() {
        var dome = new Zone(DOME,Vec3.ZERO,3);
        var cube = new Zone(CUBE,Vec3.ZERO,3);
        for (Zone z : new Zone[]{dome,cube}) {
            check(z.entry(new Vec3(-30,0,0),new Vec3(30,0,0)) == .45);
            check(z.entry(new Vec3(-8,3,0),new Vec3(8,3,0)) == 1);
            check(z.entry(Vec3.ZERO,new Vec3(9,0,0)) == 1);
            check(z.entry(new Vec3(3,0,0),Vec3.ZERO)==0);
            check(z.entry(new Vec3(5,0,0),new Vec3(3.1,0,0))==1);
            check(z.entry(new Vec3(4,0,0),new Vec3(9,0,0))==1);
            for (var edge : Fractures.mesh(z.shape())) {
                for (Vec3 v : new Vec3[]{edge.a(),edge.b()})
                    check(Math.abs((z.shape()==CUBE ? Zone.maxAxis(v) : v.length())-1)<1e-8);
            }
        }
        check(cube.entry(new Vec3(-9,9,9),new Vec3(9,-9,-9))==1.0/3);
        check(cube.entry(new Vec3(-9,2.95,2.95),new Vec3(9,2.95,2.95))==1.0/3);
        check(dome.entry(new Vec3(-9,2.95,2.95),new Vec3(9,2.95,2.95))==1);
        for (int i=0; i<=12; i++) check(Fractures.stage(i,12)==(i==0 || i>9 ? 0 : i>6 ? 1 : i>=3 ? 2 : 3));
        var effects = new FunEffects();
        effects.hit(1,true,true);
        check(effects.burst(1)==0);
        var old = new java.util.Properties(); old.setProperty("fullscreenImpact","true"); effects.load(old);
        check(!effects.on(FunEffects.Option.FRAMES));
        effects.toggle(FunEffects.Option.FRAMES);
        effects.hit(1,true,false);
        effects.hit(1,false,true);
        check(effects.burst(1)==0);
        for (long t=0; t<1800; ++t) {
            long ns=t*1_000_000;
            effects.hit(ns,true,true);
            if (t==0) check(effects.burst(ns)==1);
            if (t<=48) check(effects.burst(ns)==1);
            if (t>48 && t<160) check(effects.burst(ns)<effects.burst(ns-1_000_000));
            if (t>=160) check(effects.burst(ns)==0);
        }
        effects.hit(1_800_000_000L,true,true);
        check(effects.burst(1_800_000_000L)==1);
        System.out.println("PASS: segment clipping, fast crossings, tangency, corners, fracture mesh, stages and global burst limit");
        var buf = Unpooled.buffer();
        try {
            for (int max : new int[]{1,8}) {
                var decoder = Action.codec(max);
                var session = new Session(460);
                for (int n=0; n<=32; n++) {
                    if (n==17) continue;
                    buf.clear().writeZero(n);
                    check(!session.accept(decoder.decode(buf),0) && !buf.isReadable());
                }
                decoder.encode(buf.clear(),new Action(460,1,max+1));
                check(!session.accept(decoder.decode(buf),max+1));
                decoder.encode(buf.clear(),new Action(460,1,max));
                var valid = decoder.decode(buf);
                check(session.accept(valid,max));
                for (int n=0;n<100;n++) check(!session.accept(valid,max));
                check(!session.accept(new Action(460,2,max),0));
                check(!session.accept(new Action(460,2,max),max));
                check(session.accept(new Action(460,3,0),0));
                var next = new Session(461);
                check(!next.accept(valid,max));
                check(next.accept(new Action(461,1,max),max));
            }
            check(!RequestRules.empty(buf.clear().writeByte(1)));
            check(RequestRules.empty(buf.clear()));
        } finally { buf.release(); }
        System.out.println("PASS: malformed lengths, invalid values, stale slots, prior sessions, duplicates and valid controls");
    }
}
