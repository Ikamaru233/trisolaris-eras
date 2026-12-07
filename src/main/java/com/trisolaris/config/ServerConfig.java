package com.trisolaris.config;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class ServerConfig {
    public enum CalendarFogMode {
        /** Always show exact MM:SS era timer (disables calendar fog). */
        OFF,
        /** Hide exact timer until cycle decode (100%) or T1 Orbital Prediction is unlocked. */
        T1_UNLOCK,
        /** Progressive tech ladder: Blind (??:??) -> T1 Coarse buckets -> T3 Silicon minute est. -> Cycle 100% / T4 Unified Field exact MM:SS. */
        PROGRESSIVE
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.ConfigValue<List<? extends String>> AFFECTED_DIMENSIONS;
    public static final ModConfigSpec.DoubleValue FIRST_STABLE_ERA_MULTIPLIER;
    public static final ModConfigSpec.IntValue SOLO_PROTECTION_THRESHOLD;
    public static final ModConfigSpec.DoubleValue NATURAL_CHAOS_CAP;
    public static final ModConfigSpec.DoubleValue DEHYDRATE_FAST_FORWARD_RATIO;
    public static final ModConfigSpec.BooleanValue ALLOW_DEHYDRATE_IN_STABLE_ERA;
    public static final ModConfigSpec.BooleanValue REQUIRE_ORRERY_FOR_CHAOS_HUD;
    public static final ModConfigSpec.EnumValue<CalendarFogMode> CALENDAR_FOG_MODE;
    public static final ModConfigSpec.BooleanValue EXEMPT_FIRST_STABLE_ERA_FROM_FOG;
    public static final ModConfigSpec.IntValue RESPAWN_GRACE_SECONDS;

    public static final ModConfigSpec.BooleanValue RANDOMIZE_ERA_DURATIONS;
    public static final ModConfigSpec.BooleanValue SCALE_RANDOMNESS_WITH_TECH;
    public static final ModConfigSpec.DoubleValue STABLE_DURATION_MIN_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue STABLE_DURATION_MAX_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue CHAOTIC_DURATION_MIN_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue CHAOTIC_DURATION_MAX_MULTIPLIER;
    public static final ModConfigSpec.IntValue STABLE_ERA_DURATION_TICKS;
    public static final ModConfigSpec.IntValue CRYO_ERA_DURATION_TICKS;
    public static final ModConfigSpec.IntValue SCORCH_ERA_DURATION_TICKS;
    public static final ModConfigSpec.IntValue ZERO_G_ERA_DURATION_TICKS;
    public static final ModConfigSpec.IntValue ECLIPSE_ERA_DURATION_TICKS;
    public static final ModConfigSpec.IntValue EMP_ERA_DURATION_TICKS;

    public static final ModConfigSpec.IntValue GREAT_RIP_BLOCKS_PER_TICK;
    public static final ModConfigSpec.IntValue GREAT_RIP_DURATION_TICKS;
    public static final ModConfigSpec.IntValue SHELTER_BASE_RADIUS;
    public static final ModConfigSpec.IntValue OUTPOST_BASE_CYCLE_TICKS;
    public static final ModConfigSpec.DoubleValue OUTPOST_FAULT_CHANCE_PER_MINUTE;

    public static final ModConfigSpec SPEC;

    static {
        BUILDER.push("world_engine");

        AFFECTED_DIMENSIONS = BUILDER
                .comment("Dimensions affected by Trisolaris Era hazards and sky effects.")
                .defineListAllowEmpty(
                        "affectedDimensions",
                        List.of("minecraft:overworld"),
                        () -> "minecraft:overworld",
                        o -> o instanceof String s && ResourceLocation.tryParse(s) != null
                );

        FIRST_STABLE_ERA_MULTIPLIER = BUILDER
                .comment("Duration multiplier for the very first Stable Era in a new world (newcomer protection).")
                .defineInRange("firstStableEraMultiplier", 1.5, 1.0, 10.0);

        SOLO_PROTECTION_THRESHOLD = BUILDER
                .comment("Online player count at or below which solo protection activates (blocks chaos growth, dual chaotic streaks, and random Great Rips).")
                .defineInRange("soloProtectionThreshold", 1, 0, 100);

        NATURAL_CHAOS_CAP = BUILDER
                .comment("Maximum chaos level reachable naturally before breaking the 85% lock via Stellar Manipulator.")
                .defineInRange("naturalChaosCap", 85.0, 20.0, 95.0);

        DEHYDRATE_FAST_FORWARD_RATIO = BUILDER
                .comment("Fraction of online non-spectator players that must be dehydrated simultaneously to trigger era fast-forward.")
                .defineInRange("dehydrateFastForwardRatio", 0.75, 0.25, 1.0);

        ALLOW_DEHYDRATE_IN_STABLE_ERA = BUILDER
                .comment("Allow players to dehydrate during Stable Era to fast-forward directly into the next scheduled Chaotic Era.")
                .define("allowDehydrateInStableEra", true);

        REQUIRE_ORRERY_FOR_CHAOS_HUD = BUILDER
                .comment("If true, exact chaos level on HUD stays hidden until players deploy a Chaos Orrery block.")
                .define("requireOrreryForChaosHud", true);

        CALENDAR_FOG_MODE = BUILDER
                .comment("Calendar fog mode controlling how era remaining time unlocks with technology: OFF, T1_UNLOCK, or PROGRESSIVE.")
                .defineEnum("calendarFogMode", CalendarFogMode.PROGRESSIVE);

        EXEMPT_FIRST_STABLE_ERA_FROM_FOG = BUILDER
                .comment("If true, the very first Stable Era in a new world shows exact remaining time for newcomer guidance.")
                .define("exemptFirstStableEraFromFog", true);

        RESPAWN_GRACE_SECONDS = BUILDER
                .comment("Seconds of environmental hazard immunity granted to players after respawning.")
                .defineInRange("respawnGraceSeconds", 60, 0, 600);

        BUILDER.pop();

        BUILDER.push("era_durations");

        RANDOMIZE_ERA_DURATIONS = BUILDER
                .comment("Randomize Stable and Chaotic Era durations around their baselines using a triangular distribution (like Three-Body).")
                .define("randomizeEraDurations", true);

        SCALE_RANDOMNESS_WITH_TECH = BUILDER
                .comment("Gently widen duration randomness as server research advances (keeps early T0/T1 eras forgiving).")
                .define("scaleRandomnessWithTech", true);

        STABLE_DURATION_MIN_MULTIPLIER = BUILDER
                .comment("Minimum duration multiplier for randomized Stable Eras (0.45 of 15m = ~6m45s).")
                .defineInRange("stableDurationMinMultiplier", 0.45, 0.15, 1.0);

        STABLE_DURATION_MAX_MULTIPLIER = BUILDER
                .comment("Maximum duration multiplier for randomized Stable Eras (1.50 of 15m = 22m30s).")
                .defineInRange("stableDurationMaxMultiplier", 1.50, 1.0, 4.0);

        CHAOTIC_DURATION_MIN_MULTIPLIER = BUILDER
                .comment("Minimum duration multiplier for randomized Chaotic Eras (0.55 of 10m = 5m30s).")
                .defineInRange("chaoticDurationMinMultiplier", 0.55, 0.15, 1.0);

        CHAOTIC_DURATION_MAX_MULTIPLIER = BUILDER
                .comment("Maximum duration multiplier for randomized Chaotic Eras (1.55 of 10m = 15m30s; capped at 1.15x under solo protection).")
                .defineInRange("chaoticDurationMaxMultiplier", 1.55, 1.0, 4.0);

        STABLE_ERA_DURATION_TICKS = BUILDER
                .comment("Default duration of Stable Era in ticks (18000 = 15 minutes).")
                .defineInRange("stableEraDurationTicks", 18000, 100, 720000);

        CRYO_ERA_DURATION_TICKS = BUILDER
                .comment("Default duration of Cryo Freeze Era in ticks (12000 = 10 minutes).")
                .defineInRange("cryoEraDurationTicks", 12000, 100, 720000);

        SCORCH_ERA_DURATION_TICKS = BUILDER
                .comment("Default duration of Triple-Sun Scorch Era in ticks (12000 = 10 minutes).")
                .defineInRange("scorchEraDurationTicks", 12000, 100, 720000);

        ZERO_G_ERA_DURATION_TICKS = BUILDER
                .comment("Default duration of Zero-G Sky Era in ticks (12000 = 10 minutes).")
                .defineInRange("zeroGEraDurationTicks", 12000, 100, 720000);

        ECLIPSE_ERA_DURATION_TICKS = BUILDER
                .comment("Default duration of Eclipse Miasma Era in ticks (12000 = 10 minutes).")
                .defineInRange("eclipseEraDurationTicks", 12000, 100, 720000);

        EMP_ERA_DURATION_TICKS = BUILDER
                .comment("Default duration of EMP Surge Era in ticks (10800 = 9 minutes).")
                .defineInRange("empEraDurationTicks", 10800, 100, 720000);

        BUILDER.pop();

        BUILDER.push("mechanics");

        GREAT_RIP_BLOCKS_PER_TICK = BUILDER
                .comment("Hard cap on blocks ripped per server tick during Great Rip for lag-free slicing.")
                .defineInRange("greatRipBlocksPerTick", 60, 5, 160);

        GREAT_RIP_DURATION_TICKS = BUILDER
                .comment("Duration of a Great Rip event in ticks (2400 = 2 minutes).")
                .defineInRange("greatRipDurationTicks", 2400, 200, 24000);

        SHELTER_BASE_RADIUS = BUILDER
                .comment("Base protection radius of Civilization Shelter Core in blocks (expanded to 64 with Biosphere Domes research).")
                .defineInRange("shelterBaseRadius", 48, 16, 128);

        OUTPOST_BASE_CYCLE_TICKS = BUILDER
                .comment("Base mining cycle duration in ticks for an Mk.I Outpost Miner (1400 = 70 seconds).")
                .defineInRange("outpostBaseCycleTicks", 1400, 60, 12000);

        OUTPOST_FAULT_CHANCE_PER_MINUTE = BUILDER
                .comment("Base fault probability per minute for unprotected Outpost Miners during Chaotic Eras.")
                .defineInRange("outpostFaultChancePerMinute", 0.14, 0.0, 1.0);

        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private ServerConfig() {
    }

    public static boolean isAffectedDimension(ResourceLocation dimId) {
        if (!SPEC.isLoaded()) {
            return "minecraft:overworld".equals(dimId.toString());
        }
        String key = dimId.toString();
        for (String allowed : AFFECTED_DIMENSIONS.get()) {
            if (key.equals(allowed)) {
                return true;
            }
        }
        return false;
    }

    public static double getFirstStableEraMultiplier() {
        return SPEC.isLoaded() ? FIRST_STABLE_ERA_MULTIPLIER.get() : 1.5;
    }

    public static int getSoloProtectionThreshold() {
        return SPEC.isLoaded() ? SOLO_PROTECTION_THRESHOLD.get() : 1;
    }

    public static float getNaturalChaosCap() {
        return SPEC.isLoaded() ? NATURAL_CHAOS_CAP.get().floatValue() : 85.0f;
    }

    public static double getDehydrateFastForwardRatio() {
        return SPEC.isLoaded() ? DEHYDRATE_FAST_FORWARD_RATIO.get() : 0.75;
    }

    public static boolean allowDehydrateInStableEra() {
        return !SPEC.isLoaded() || ALLOW_DEHYDRATE_IN_STABLE_ERA.get();
    }

    public static boolean requireOrreryForChaosHud() {
        return !SPEC.isLoaded() || REQUIRE_ORRERY_FOR_CHAOS_HUD.get();
    }

    public static CalendarFogMode getCalendarFogMode() {
        return SPEC.isLoaded() ? CALENDAR_FOG_MODE.get() : CalendarFogMode.PROGRESSIVE;
    }

    public static boolean exemptFirstStableEraFromFog() {
        return !SPEC.isLoaded() || EXEMPT_FIRST_STABLE_ERA_FROM_FOG.get();
    }

    public static boolean randomizeEraDurations() {
        return !SPEC.isLoaded() || RANDOMIZE_ERA_DURATIONS.get();
    }

    public static boolean scaleRandomnessWithTech() {
        return !SPEC.isLoaded() || SCALE_RANDOMNESS_WITH_TECH.get();
    }

    public static double getStableDurationMinMultiplier() {
        return SPEC.isLoaded() ? STABLE_DURATION_MIN_MULTIPLIER.get() : 0.45;
    }

    public static double getStableDurationMaxMultiplier() {
        return SPEC.isLoaded() ? STABLE_DURATION_MAX_MULTIPLIER.get() : 1.50;
    }

    public static double getChaoticDurationMinMultiplier() {
        return SPEC.isLoaded() ? CHAOTIC_DURATION_MIN_MULTIPLIER.get() : 0.55;
    }

    public static double getChaoticDurationMaxMultiplier() {
        return SPEC.isLoaded() ? CHAOTIC_DURATION_MAX_MULTIPLIER.get() : 1.55;
    }

    public static int getRespawnGraceTicks() {
        return (SPEC.isLoaded() ? RESPAWN_GRACE_SECONDS.get() : 60) * 20;
    }

    public static int getStableEraDurationTicks() {
        return SPEC.isLoaded() ? STABLE_ERA_DURATION_TICKS.get() : 18000;
    }

    public static int getCryoEraDurationTicks() {
        return SPEC.isLoaded() ? CRYO_ERA_DURATION_TICKS.get() : 12000;
    }

    public static int getScorchEraDurationTicks() {
        return SPEC.isLoaded() ? SCORCH_ERA_DURATION_TICKS.get() : 12000;
    }

    public static int getZeroGEraDurationTicks() {
        return SPEC.isLoaded() ? ZERO_G_ERA_DURATION_TICKS.get() : 12000;
    }

    public static int getEclipseEraDurationTicks() {
        return SPEC.isLoaded() ? ECLIPSE_ERA_DURATION_TICKS.get() : 12000;
    }

    public static int getEmpEraDurationTicks() {
        return SPEC.isLoaded() ? EMP_ERA_DURATION_TICKS.get() : 10800;
    }

    public static int getGreatRipBlocksPerTick() {
        return SPEC.isLoaded() ? GREAT_RIP_BLOCKS_PER_TICK.get() : 60;
    }

    public static int getGreatRipDurationTicks() {
        return SPEC.isLoaded() ? GREAT_RIP_DURATION_TICKS.get() : 2400;
    }

    public static int getShelterBaseRadius() {
        return SPEC.isLoaded() ? SHELTER_BASE_RADIUS.get() : 48;
    }

    public static int getOutpostBaseCycleTicks() {
        return SPEC.isLoaded() ? OUTPOST_BASE_CYCLE_TICKS.get() : 1400;
    }

    public static double getOutpostFaultChancePerMinute() {
        return SPEC.isLoaded() ? OUTPOST_FAULT_CHANCE_PER_MINUTE.get() : 0.14;
    }
}
