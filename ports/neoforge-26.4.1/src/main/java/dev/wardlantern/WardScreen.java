package dev.wardlantern;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static dev.wardlantern.WardLantern.*;

final class WardScreen extends Screen {
    private static final String[] TABS = {"display", "fun", "rules"};
    private final Map<Button, Supplier<Component>> tips = new LinkedHashMap<>();
    private final Screen parent;
    private Button recharge, shape;
    private int x, y, page;
    private Button anchor;
    private long since;
    private boolean byKey;

    WardScreen(Screen parent) {
        super(label("title"));
        this.parent = parent;
    }

    static Component label(String key, Object... args) {
        return Component.translatable("wardlantern.settings." + key, args);
    }
    static Component state(boolean on) { return label(on ? "on" : "off"); }

    private Button control(int left, int top, int width, Component text, String key, Button.OnPress click) {
        Supplier<Component> tip = () -> {
            Component base = label(key + ".tip");
            if (!key.equals("shape") && !key.equals("recharge")) return base;
            Policy p = WardClient.policy;
            if (p != null && p.editable()) return base;
            return base.copy().append(" ").append(label(p == null ? "offline" : "locked"));
        };
        var button = Button.builder(text, click).bounds(x + left, y + top, width, 20)
                .createNarration(name -> name.get().append(". ").append(tip.get())).build();
        tips.put(button, tip);
        return addRenderableWidget(button);
    }

    private Button row(int i, String key, Supplier<Component> value, Runnable change) {
        return control(10, 59 + 23*i, 268, value.get(), key, b -> {
            change.run();
            b.setMessage(value.get());
        });
    }

    @Override protected void init() {
        tips.clear();
        shape = recharge = null;
        x = minecraft.level == null ? (width-288)/2 : Math.max(4, width/2-294);
        y = Math.max(2, (height-207)/2);
        var settings = WardClient.instance;
        for (int i = 0; i < TABS.length; i++) {
            int tab = i;
            control(10 + 90*i, 29, 88, label(TABS[i]), TABS[i], b -> {
                if (page == tab) return;
                page = tab;
                rebuildWidgets();
                setInitialFocus(tips.keySet().stream().skip(tab).findFirst().orElseThrow());
            });
        }
        if (page == 0) {
            row(0, "mode", settings::displayLabel, settings::cycle);
            row(1, "outline", settings::outlineLabel, settings::switchOutline);
            row(2, "item", settings::itemLabel, settings::switchItem);
            row(3, "grip", () -> label("grip", state(WardClient.grip)), settings::switchGrip);
            row(4, "hud", settings::hudLabel, settings::cycleHud);
        } else if (page == 1) {
            for (var option : FunEffects.Option.values())
                row(option.ordinal(), option.key, () -> label(option.key, option==FunEffects.Option.FRAMES ? label("frames."+settings.fun.frames().name()) : state(settings.fun.on(option))),
                        () -> settings.switchEffect(option));
        } else {
            // Read-only rows remain focusable for keyboard users and narration.
            shape = control(10, 59, 268, Component.empty(), "shape", b -> {
                Policy p = WardClient.policy;
                if (p != null && p.editable()) ClientPacketDistributor.sendToServer(new SetShape(WardClient.action(p.cube() ? 0 : 1)));
            });
            recharge = control(10, 82, 268, Component.empty(), "recharge", b -> {
                Policy p = WardClient.policy;
                if (p != null && p.editable()) ClientPacketDistributor.sendToServer(new SetRecharge(WardClient.action(p.auto() ? 0 : 1)));
            });
            control(10, 105, 268, label("delay"), "delay", b -> {});
            control(10, 128, 268, label("interval"), "interval", b -> {});
            updatePolicy();
        }
        control(10, 179, 268, Component.translatable("gui.done"), "done", b -> onClose());
        if (minecraft.level != null && minecraft.getConnection() != null && net.neoforged.neoforge.network.registration.NetworkRegistry.hasChannel((net.neoforged.neoforge.common.extensions.ICommonPacketListener)minecraft.getConnection(),ReadPolicy.TYPE.id()))
            ClientPacketDistributor.sendToServer(new ReadPolicy(true));
    }

    void updatePolicy() {
        if (shape == null) return;
        var p = WardClient.policy;
        Component lock = p != null && p.editable() ? Component.empty() : label("readonly");
        shape.setMessage(label("shape", p == null ? "—" : label(p.cube() ? "cube" : "dome"), lock));
        recharge.setMessage(label("recharge", p == null ? "—" : p.auto() ? "AUTO" : "MANUAL", lock));
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }

    @Override public void extractBackground(GuiGraphicsExtractor gui) {
        if (minecraft.level == null) super.extractBackground(gui);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor gui) {
        extractBackground(gui);
        gui.fill(x, y, x + 288, y + 207, 0xf5161323);
        gui.fill(x, y, x + 288, y + 2, 0xffb697ff);
        gui.centeredText(font, title, x + 144, y + 11, 0xfff0e2ff);
        int accent = page == 2 ? 0xffefca83 : 0xffa4efea;
        gui.fill(x+10+90*page, y+50, x+98+90*page, y+52, accent);
        if (page == 1) gui.centeredText(font, label("fun.note"), x+144, y+134, 0xffd5bdff);
        super.extractRenderState(gui);
        boolean keys = minecraft.getLastInputType().isKeyboard();
        Button next = null;
        for (var b : tips.keySet()) {
            if (keys ? b.isFocused() : b.isHovered()) { next = b; break; }
        }
        long now = System.nanoTime();
        if (anchor != next || byKey != keys) {
            anchor = next;
            byKey = keys;
            since = now;
        }
        if (anchor == null || now-since < 300_000_000L) return;
        int left = keys ? anchor.getX()+anchor.getWidth()/2 : gui.mouseX();
        int top = keys ? anchor.getY()+10 : gui.mouseY();
        var lines = font.split(tips.get(anchor).get(), Math.min(210,width-20));
        gui.setTooltipForNextFrame(font, lines, (w,h,mx,my,tw,th) -> {
            int px = mx+12+tw+6 <= w ? mx+12 : mx-tw-12;
            int py = my+17+th+6 <= h ? my+17 : my-th-17;
            return new org.joml.Vector2i(Math.clamp(px,6,w-tw-6),Math.clamp(py,6,h-th-6));
        }, left, top, true);
    }
}
