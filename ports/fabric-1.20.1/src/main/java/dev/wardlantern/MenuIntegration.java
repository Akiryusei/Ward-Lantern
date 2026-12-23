package dev.wardlantern;

import com.terraformersmc.modmenu.api.*;

public final class MenuIntegration implements ModMenuApi {
    @Override public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return WardScreen::new;
    }
}
