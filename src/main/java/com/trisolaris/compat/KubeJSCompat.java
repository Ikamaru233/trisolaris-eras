package com.trisolaris.compat;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.TrisolarisAPI;
import com.trisolaris.api.event.EraChangeEvent;
import com.trisolaris.api.event.ResearchUnlockEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Soft-dependency integration bridge for KubeJS 1.21.1.
 * <p>
 * Example KubeJS server script ({@code kubejs/server_scripts/trisolaris_integration.js}):
 * <pre>{@code
 * const KubeJSCompat = Java.loadClass('com.trisolaris.compat.KubeJSCompat')
 * const TrisolarisAPI = Java.loadClass('com.trisolaris.api.TrisolarisAPI')
 *
 * // Always clear previous listeners on script load so /reload never duplicates callbacks
 * KubeJSCompat.clearListeners()
 *
 * KubeJSCompat.onResearchUnlocked(event => {
 *   const level = event.getLevel()
 *   if (event.getResearchIdString() === 'trisolaris_eras:single_star_ascension') {
 *     level.getServer().tell('§6[Modpack] §eSingle-Star Ascension unlocked!')
 *   }
 * })
 *
 * KubeJSCompat.onEraChanged(event => {
 *   const level = event.getLevel()
 *   const era = TrisolarisAPI.getCurrentEraName(level)
 *   const singleStar = TrisolarisAPI.isSingleStarMode(level)
 *   console.info(`[Trisolaris] Era=${era}, SingleStar=${singleStar}`)
 * })
 * }</pre>
 */
public final class KubeJSCompat {
    private static final List<Consumer<ResearchUnlockEvent>> RESEARCH_LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<Consumer<EraChangeEvent.Post>> ERA_CHANGE_LISTENERS = new CopyOnWriteArrayList<>();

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

    /**
     * Clears all registered KubeJS callbacks. Call this at the top of your KubeJS server script
     * before re-registering listeners to prevent duplicate callback invocation across {@code /reload}.
     */
    public static void clearListeners() {
        RESEARCH_LISTENERS.clear();
        ERA_CHANGE_LISTENERS.clear();
    }

    public static void onResearchUnlocked(Consumer<ResearchUnlockEvent> callback) {
        if (callback != null) {
            RESEARCH_LISTENERS.add(callback);
        }
    }

    public static void onEraChanged(Consumer<EraChangeEvent.Post> callback) {
        if (callback != null) {
            ERA_CHANGE_LISTENERS.add(callback);
        }
    }

    public static Class<TrisolarisAPI> api() {
        return TrisolarisAPI.class;
    }
}
