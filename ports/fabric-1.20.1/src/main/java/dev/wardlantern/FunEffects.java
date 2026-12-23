package dev.wardlantern;

import java.util.EnumSet;
import java.util.Properties;

/** Local preferences and admission budget. No world, packet, or damage state. */
final class FunEffects {
    enum Option {
        FRAMES("impactFrames"), HEAVY("heavyImpact"), BREAK("stylizedBreak");
        final String key;
        Option(String key) { this.key = key; }
    }

    private final EnumSet<Option> enabled = EnumSet.noneOf(Option.class);
    enum FrameMode { OFF, HITS_AND_BREACH, BREACH_ONLY }
    private FrameMode frames=FrameMode.OFF;
    FrameMode frames(){return frames;}
    private int nextImpact, nextBreak;
    private long burstStart;
    private boolean started;

    // One monotonic clock per client. No queues, no restart on another hit,
    // and no loss of the quiet period across level changes or GUI switches.
    boolean hit(long now, boolean visible, boolean inside) {
        return frame(now,visible,inside,false);
    }
    boolean frame(long now, boolean visible, boolean inside, boolean breach) {
        if (!visible || !inside || frames==FrameMode.OFF || !breach && frames==FrameMode.BREACH_ONLY || started && now-burstStart < 1_800_000_000L) return false;
        burstStart = now;
        started = true;
        return true;
    }

    float burst(long now) {
        if (!started || !on(Option.FRAMES)) return 0;
        // One illustrated held cel followed by one monotonic fade. Never pause the game.
        float age = Compat.clamp((now-burstStart-48_000_000L)/112_000_000f, 0, 1);
        return 1 - age*age*(3-2*age);
    }

    // A previous opt-in to a local star does not opt into a fullscreen effect.
    private String preference(Option o) { return o == Option.FRAMES ? "mangaImpact" : o.key; }

    boolean on(Option option) { return option==Option.FRAMES ? frames!=FrameMode.OFF : enabled.contains(option); }
    void toggle(Option option) { if(option==Option.FRAMES){frames=FrameMode.values()[(frames.ordinal()+1)%FrameMode.values().length];return;} if (!enabled.remove(option)) enabled.add(option); }
    void reset() { nextImpact = nextBreak = 0; }

    void load(Properties props) {
        enabled.clear();
        // Pre-0.4.6 small contact stars never imply opt-in to a fullscreen shader.
        frames=Boolean.parseBoolean(props.getProperty("mangaImpact","false").strip()) ? FrameMode.HITS_AND_BREACH : FrameMode.OFF;
        if(props.containsKey("impactFrameMode"))try {frames=FrameMode.valueOf(props.getProperty("impactFrameMode").strip());}catch(IllegalArgumentException ex){frames=FrameMode.OFF;}
        for (Option option : Option.values())
            if (option!=Option.FRAMES && Boolean.parseBoolean(props.getProperty(preference(option), "false").strip())) enabled.add(option);
    }

    String serialize() {
        var output = new StringBuilder("# Optional visual effects on this client only.\n");
        output.append("impactFrameMode=").append(frames).append('\n');
        for (Option option : Option.values()) if(option!=Option.FRAMES)
            output.append(preference(option)).append('=').append(on(option)).append('\n');
        return output.toString();
    }

    // One accent per client per window, even across overlapping wards.
    // A final blow can always supersede a contact in the same tick.
    boolean impact(int tick, boolean visible) {
        if (!visible || tick < nextImpact || !on(Option.HEAVY)) return false;
        nextImpact = tick + 9;
        return true;
    }
    boolean breach(int tick, boolean visible) {
        if (!visible || tick < nextBreak || !on(Option.BREAK)) return false;
        nextBreak = tick + 11;
        return true;
    }
}
