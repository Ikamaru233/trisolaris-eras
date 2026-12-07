package com.trisolaris.client;

import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.CryoEra;
import com.trisolaris.era.StableEra;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-side mirror of server EraSavedData and local PlayerStateAttachment.
 */
public final class ClientEraState {
    private static ResourceLocation currentEraId = StableEra.ID;
    private static ResourceLocation nextEraId = CryoEra.ID;
    private static int remainingTicks = 12000;
    private static int totalEraTicks = 12000;
    private static float chaosLevel = 0.0f;
    private static boolean fastForwardActive = false;
    private static boolean singleStarMode = false;
    private static boolean singleStarTempOverride = false;
    private static boolean chaosLockBroken = false;
    private static boolean greatRipActive = false;
    private static boolean forecastDecoded = false;
    private static boolean soloProtected = true;
    private static boolean chaosTelemetryUnlocked = false;
    private static float lastChaosDelta = 0.0f;
    private static int outpostAlertCount = 0;
    private static int totalFlops = 0;
    private static int astralDecodeProgress = 0;
    private static int calendarPrecision = EraSavedData.PRECISION_EXACT;
    private static int nextDurationClass = EraSavedData.DURATION_CLASS_HIDDEN;

    private static float hypothermia = 0.0f;
    private static float heatstroke = 0.0f;
    private static float staticCharge = 0.0f;
    private static int respawnGraceTicks = 0;
    private static boolean dehydrated = false;
    private static int dehydrateCooldownEras = 0;

    private ClientEraState() {
    }

    public static void updateWorld(
            ResourceLocation currentEra,
            ResourceLocation nextEra,
            int remaining,
            int total,
            float chaos,
            boolean fastForward,
            boolean singleStar,
            boolean singleStarOverride,
            boolean lockBroken,
            boolean greatRip,
            boolean decoded,
            boolean solo,
            boolean telemetryUnlocked,
            float chaosDelta,
            int alerts,
            int flops,
            int decodeProg,
            int precision,
            int nextDurClass
    ) {
        currentEraId = currentEra;
        nextEraId = nextEra;
        remainingTicks = Math.max(0, remaining);
        totalEraTicks = Math.max(1, total);
        chaosLevel = chaos;
        fastForwardActive = fastForward;
        singleStarMode = singleStar;
        singleStarTempOverride = singleStar && singleStarOverride;
        chaosLockBroken = lockBroken;
        greatRipActive = greatRip;
        forecastDecoded = decoded;
        soloProtected = solo;
        chaosTelemetryUnlocked = telemetryUnlocked;
        lastChaosDelta = chaosDelta;
        outpostAlertCount = Math.max(0, alerts);
        totalFlops = Math.max(0, flops);
        astralDecodeProgress = Math.max(0, Math.min(100, decodeProg));
        calendarPrecision = Math.max(EraSavedData.PRECISION_BLIND, Math.min(EraSavedData.PRECISION_ETERNAL, precision));
        nextDurationClass = Math.max(EraSavedData.DURATION_CLASS_HIDDEN, Math.min(EraSavedData.DURATION_CLASS_LONG, nextDurClass));
    }

    public static void updatePlayer(
            float hypo,
            float heat,
            float stat,
            int grace,
            boolean isDehydrated,
            int cooldownEras
    ) {
        hypothermia = hypo;
        heatstroke = heat;
        staticCharge = stat;
        respawnGraceTicks = Math.max(0, grace);
        dehydrated = isDehydrated;
        dehydrateCooldownEras = cooldownEras;
    }

    public static void reset() {
        currentEraId = StableEra.ID;
        nextEraId = CryoEra.ID;
        remainingTicks = 12000;
        totalEraTicks = 12000;
        chaosLevel = 0.0f;
        fastForwardActive = false;
        singleStarMode = false;
        singleStarTempOverride = false;
        chaosLockBroken = false;
        greatRipActive = false;
        forecastDecoded = false;
        soloProtected = true;
        chaosTelemetryUnlocked = false;
        lastChaosDelta = 0.0f;
        outpostAlertCount = 0;
        totalFlops = 0;
        astralDecodeProgress = 0;
        calendarPrecision = EraSavedData.PRECISION_EXACT;
        nextDurationClass = EraSavedData.DURATION_CLASS_HIDDEN;
        hypothermia = 0.0f;
        heatstroke = 0.0f;
        staticCharge = 0.0f;
        respawnGraceTicks = 0;
        dehydrated = false;
        dehydrateCooldownEras = 0;
    }

    public static ResourceLocation getCurrentEraId() { return currentEraId; }
    public static ResourceLocation getNextEraId() { return nextEraId; }
    public static int getRemainingTicks() { return remainingTicks; }
    public static int getTotalEraTicks() { return totalEraTicks; }
    public static float getChaosLevel() { return chaosLevel; }
    public static boolean isFastForwardActive() { return fastForwardActive; }
    public static boolean isSingleStarMode() { return singleStarMode; }
    public static boolean isSingleStarTempOverride() { return singleStarTempOverride; }
    public static boolean isChaosLockBroken() { return chaosLockBroken; }
    public static boolean isGreatRipActive() { return greatRipActive; }
    public static boolean isForecastDecoded() { return forecastDecoded; }
    public static boolean isSoloProtected() { return soloProtected; }
    public static boolean isChaosTelemetryUnlocked() { return chaosTelemetryUnlocked; }
    public static float getLastChaosDelta() { return lastChaosDelta; }
    public static int getOutpostAlertCount() { return outpostAlertCount; }
    public static int getTotalFlops() { return totalFlops; }
    public static int getAstralDecodeProgress() { return astralDecodeProgress; }
    public static int getCalendarPrecision() { return calendarPrecision; }
    public static int getNextDurationClass() { return nextDurationClass; }

    public static float getHypothermia() { return hypothermia; }
    public static float getHeatstroke() { return heatstroke; }
    public static float getStaticCharge() { return staticCharge; }
    public static int getRespawnGraceTicks() { return respawnGraceTicks; }
    public static boolean isDehydrated() { return dehydrated; }
    public static int getDehydrateCooldownEras() { return dehydrateCooldownEras; }

    public static boolean isInOmenWindow() {
        if ((singleStarMode && !singleStarTempOverride) || totalEraTicks <= 0) {
            return false;
        }
        int omenWindow = EraSavedData.computeOmenWindowTicks(totalEraTicks);
        return omenWindow > 0 && remainingTicks <= omenWindow;
    }

    public static float getOmenBlendFactor() {
        if ((singleStarMode && !singleStarTempOverride) || totalEraTicks <= 0) {
            return 0.0f;
        }
        int omenWindow = EraSavedData.computeOmenWindowTicks(totalEraTicks);
        if (omenWindow <= 0 || remainingTicks >= omenWindow) {
            return 0.0f;
        }
        return Math.max(0.0f, Math.min(1.0f, (omenWindow - remainingTicks) / (float) omenWindow));
    }

    public static float getOmenProgress() {
        return getOmenBlendFactor();
    }
}
