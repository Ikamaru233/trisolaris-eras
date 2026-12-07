package com.trisolaris.era;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.Era;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Decoupled registry of all 6 Era implementations.
 */
public final class EraRegistry {
    private static final Map<ResourceLocation, Era> ERAS = new LinkedHashMap<>();
    private static final List<ResourceLocation> CHAOTIC_POOL = new ArrayList<>();

    static {
        register(new StableEra(), false);
        register(new CryoEra(), true);
        register(new ScorchEra(), true);
        register(new ZeroGEra(), true);
        register(new EclipseEra(), true);
        register(new EmpEra(), true);
    }

    private EraRegistry() {
    }

    public static void register(Era era, boolean chaotic) {
        ERAS.put(era.getId(), era);
        if (chaotic && !CHAOTIC_POOL.contains(era.getId())) {
            CHAOTIC_POOL.add(era.getId());
        }
    }

    public static Era getOrDefault(ResourceLocation id) {
        Era era = ERAS.get(id);
        return era != null ? era : ERAS.get(StableEra.ID);
    }

    public static Optional<Era> get(ResourceLocation id) {
        return Optional.ofNullable(ERAS.get(id));
    }

    public static Optional<Era> getByShortOrFullId(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String trimmed = name.trim();
        ResourceLocation parsed = trimmed.contains(":")
                ? ResourceLocation.tryParse(trimmed)
                : ResourceLocation.tryBuild(TrisolarisErasMod.MODID, trimmed);
        if (parsed == null) {
            return Optional.empty();
        }
        return get(parsed);
    }

    public static Collection<Era> all() {
        return Collections.unmodifiableCollection(ERAS.values());
    }

    public static List<String> shortNames() {
        List<String> names = new ArrayList<>();
        for (ResourceLocation id : ERAS.keySet()) {
            names.add(id.getPath());
        }
        return names;
    }

    public static boolean isChaotic(ResourceLocation id) {
        return CHAOTIC_POOL.contains(id);
    }

    public static ResourceLocation pickNextEra(ResourceLocation currentEraId, RandomSource random) {
        return pickNextEra(currentEraId, 0.0f, true, random);
    }

    public static ResourceLocation pickNextEra(
            ResourceLocation currentEraId,
            float chaosLevel,
            boolean soloProtected,
            RandomSource random
    ) {
        if (CHAOTIC_POOL.isEmpty()) {
            return StableEra.ID;
        }
        if (StableEra.ID.equals(currentEraId)) {
            return CHAOTIC_POOL.get(random.nextInt(CHAOTIC_POOL.size()));
        }
        if (!soloProtected && chaosLevel >= 60.0f && random.nextFloat() < 0.25f && CHAOTIC_POOL.size() > 1) {
            ResourceLocation candidate = CHAOTIC_POOL.get(random.nextInt(CHAOTIC_POOL.size()));
            if (!candidate.equals(currentEraId)) {
                return candidate;
            }
        }
        return StableEra.ID;
    }
}
