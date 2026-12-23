package dev.wardlantern;

import java.io.StringReader;
import java.util.Properties;
import java.util.UUID;
import static dev.wardlantern.FunEffects.Option.*;

final class PreferencesTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    static void run() {
        check(IntegrityNotice.label("SYNC",-1,12)==null);
        check(IntegrityNotice.label("SYNC",12,12)==null);
        check(IntegrityNotice.label("SYNC",4,5).equals("Ward repaired"));
        check(IntegrityNotice.label("REFILL",12,12).equals("Amethyst refilled"));
        check(IntegrityNotice.label("HIT",12,10).equals("Ward integrity"));
        check(IntegrityNotice.label("BREAK",2,0).equals("Ward broken"));
        check(IntegrityNotice.label("OPEN",12,12)==null);
        check(IntegrityNotice.opacity(0,52)==255 && IntegrityNotice.opacity(40,52)==255);
        check(IntegrityNotice.opacity(46,52)==127 && IntegrityNotice.opacity(52,52)==0);
        check(IntegrityNotice.tint(0xffaabbcc,127)==0x7faabbcc);

        var fx=new FunEffects();var old=new Properties();old.setProperty("mangaImpact","true");fx.load(old);
        check(fx.frames()==FunEffects.FrameMode.HITS_AND_BREACH);fx.toggle(FRAMES);
        check(fx.frames()==FunEffects.FrameMode.BREACH_ONLY && !fx.frame(5,true,true,false) && !fx.frame(5,false,true,true) && fx.frame(5,true,true,true) && !fx.frame(6,true,true,true));
        var again=new Properties();try{again.load(new StringReader(fx.serialize()));}catch(java.io.IOException ex){throw new AssertionError(ex);}
        fx.load(again);check(fx.frames()==FunEffects.FrameMode.BREACH_ONLY);fx.toggle(FRAMES);check(!fx.on(FRAMES));
        for (int mask=0; mask<8; mask++) {
            var prefs = new FunEffects();
            var legacy = new Properties();
            legacy.setProperty("dome","ADAPTIVE");
            prefs.load(legacy);
            for (var opt : FunEffects.Option.values()) {
                check(!prefs.on(opt));
                if ((mask & (1<<opt.ordinal())) != 0) prefs.toggle(opt);
            }
            var restored = new FunEffects();
            var props = new Properties();
            try { props.load(new StringReader(prefs.serialize())); }
            catch (java.io.IOException e) { throw new AssertionError(e); }
            restored.load(props);
            for (var opt : FunEffects.Option.values()) check(restored.on(opt)==prefs.on(opt));
            check(!restored.impact(0,false) && !restored.breach(0,false));
            boolean hit = prefs.on(HEAVY);
            for (int i=0; i<96; ++i) {
                check(restored.impact(0,true)==(hit && i==0));
                check(restored.breach(0,true)==(prefs.on(BREAK) && i==0));
            }
            check(!restored.impact(8,true) && !restored.breach(10,true));
            check(restored.impact(9,true)==hit && restored.breach(11,true)==prefs.on(BREAK));
            restored.reset();
            check(restored.impact(0,true)==hit);
        }
        for (int m=0; m<16; m++) {
            boolean a=(m&1)!=0, b=(m&2)!=0, c=(m&4)!=0, d=(m&8)!=0;
            check(RequestRules.editable(a,b,c,d)==(m==9));
            check(RequestRules.useBlock(a,b,c,d)==(m==15));
        }
        for (int period : new int[]{5,10}) {
            var throttle = new RequestRules.Limit(period);
            var first = new UUID(0,1);
            var second = new UUID(0,2);
            for (int i=0;i<100;i++) check(throttle.allow(first,17)==(i==0));
            check(throttle.allow(second,17));
            check(!throttle.allow(first,16+period));
            check(throttle.allow(first,17+period));
            throttle.expire(100);
            check(throttle.allow(second,100));
            throttle.clear();
            check(throttle.allow(second,0));
        }
        System.out.println("PASS: optional effects, persistence, simultaneous events, permission and response limits");
    }
}
