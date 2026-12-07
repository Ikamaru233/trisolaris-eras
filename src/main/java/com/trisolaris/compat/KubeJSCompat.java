package com.trisolaris.compat;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.TrisolarisAPI;
import com.trisolaris.api.event.EraChangeEvent;
import com.trisolaris.api.event.ResearchUnlockEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Soft-dependency integration bridge for KubeJS 1.21.1.
 * KubeJS scripts can either subscribe via NeoForgeEvents or call {@link TrisolarisAPI} / {@link KubeJSCompat} directly.
 */
public final class KubeJSCompat {
    private static final List<Consumer<ResearchUnlockEvent>> RESEARCH_LISTENERS = new ArrayList<>();
    private static final List<Consumer<EraChangeEvent.Post>> ERA_CHANGE_LISTENERS = new ArrayList<>();

    private KubeJSCompat() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((ResearchUnlockEvent event) -> {
            for (Consumer<ResearchUnlockEvent> listener : RESEARCH_LISTENERS) {
                try {
                    listener.accept(event);
                } catch (Exception ex) {
                    TrisolarisErasMod.LOGGER.error("KubeJS ResearchUnlockEvent callback error", ex);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((EraChangeEvent.Post event) -> {
            for (Consumer<EraChangeEvent.Post> listener : ERA_CHANGE_LISTENERS) {
                try {
                    listener.accept(event);
                } catch (Exception ex) {
                    TrisolarisErasMod.LOGGER.error("KubeJS EraChangeEvent callback error", ex);
                }
            }
        });
        TrisolarisErasMod.LOGGER.info("KubeJS detected: TrisolarisAPI & event hooks ready for scripting.");
    }

    public static void onResearchUnlocked(Consumer<ResearchUnlockEvent> callback) {
        RESEARCH_LISTENERS.add(callback);
    }

    public static void onEraChanged(Consumer<EraChangeEvent.Post> callback) {
        ERA_CHANGE_LISTENERS.add(callback);
    }

    public static Class<TrisolarisAPI> api() {
        return TrisolarisAPI.class;
    }
}
