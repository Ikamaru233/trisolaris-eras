package com.trisolaris.compat;

import com.trisolaris.TrisolarisErasMod;
import net.neoforged.fml.ModList;

/**
 * Safely isolates optional mod integrations behind {@link ModList#isLoaded(String)}.
 */
public final class CompatManager {
    private static boolean easyVillagersLoaded = false;
    private static boolean kubeJsLoaded = false;
    private static boolean jadeLoaded = false;
    private static boolean curiosLoaded = false;

    private CompatManager() {
    }

    public static void init() {
        ModList mods = ModList.get();
        easyVillagersLoaded = mods.isLoaded("easy_villagers");
        kubeJsLoaded = mods.isLoaded("kubejs");
        jadeLoaded = mods.isLoaded("jade");
        curiosLoaded = mods.isLoaded("curios");

        if (easyVillagersLoaded) {
            EasyVillagersCompat.init();
        }
        if (kubeJsLoaded) {
            KubeJSCompat.init();
        }
        if (jadeLoaded) {
            TrisolarisErasMod.LOGGER.info("Jade detected: @WailaPlugin (JadeCompatPlugin) active for Trisolaris Eras.");
        }
        if (curiosLoaded) {
            TrisolarisErasMod.LOGGER.info("Curios detected: Stellar Goggles & thermal survival gear curio slots enabled.");
        }
    }

    public static boolean isEasyVillagersLoaded() { return easyVillagersLoaded; }
    public static boolean isKubeJsLoaded() { return kubeJsLoaded; }
    public static boolean isJadeLoaded() { return jadeLoaded; }
    public static boolean isCuriosLoaded() { return curiosLoaded; }
}
