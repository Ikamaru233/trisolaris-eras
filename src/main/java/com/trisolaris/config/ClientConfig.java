package com.trisolaris.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLE_CUSTOM_SKY_RENDERER;
    public static final ModConfigSpec.BooleanValue ENABLE_HUD;
    public static final ModConfigSpec.BooleanValue ENABLE_SCREEN_SHAKE;
    public static final ModConfigSpec.BooleanValue ENABLE_THERMAL_OVERLAYS;
    public static final ModConfigSpec.IntValue HUD_X;
    public static final ModConfigSpec.IntValue HUD_Y;

    public static final ModConfigSpec SPEC;

    static {
        BUILDER.push("client_visuals");

        ENABLE_CUSTOM_SKY_RENDERER = BUILDER
                .comment("Enable custom Three-Sun sky rendering in affected dimensions (disable for shader pack compatibility).")
                .define("enableCustomSkyRenderer", true);

        ENABLE_HUD = BUILDER
                .comment("Show the Trisolaris Era status HUD card and dynamic hazard bars.")
                .define("enableHud", true);

        ENABLE_SCREEN_SHAKE = BUILDER
                .comment("Enable camera shake during Great Rip seismic events.")
                .define("enableScreenShake", true);

        ENABLE_THERMAL_OVERLAYS = BUILDER
                .comment("Enable frost (powder snow) and heatstroke screen vignette overlays when unprotected.")
                .define("enableThermalOverlays", true);

        HUD_X = BUILDER
                .comment("Horizontal offset of the top-left Era HUD card.")
                .defineInRange("hudX", 8, 0, 1000);

        HUD_Y = BUILDER
                .comment("Vertical offset of the top-left Era HUD card.")
                .defineInRange("hudY", 8, 0, 1000);

        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    private ClientConfig() {
    }

    public static boolean isCustomSkyRendererEnabled() {
        return !SPEC.isLoaded() || ENABLE_CUSTOM_SKY_RENDERER.get();
    }

    public static boolean isHudEnabled() {
        return !SPEC.isLoaded() || ENABLE_HUD.get();
    }

    public static boolean isEraHudEnabled() {
        return isHudEnabled();
    }

    public static boolean isScreenShakeEnabled() {
        return !SPEC.isLoaded() || ENABLE_SCREEN_SHAKE.get();
    }

    public static boolean isThermalOverlaysEnabled() {
        return !SPEC.isLoaded() || ENABLE_THERMAL_OVERLAYS.get();
    }

    public static int getHudX() {
        return SPEC.isLoaded() ? HUD_X.get() : 8;
    }

    public static int getHudY() {
        return SPEC.isLoaded() ? HUD_Y.get() : 8;
    }
}
