package com.trisolaris.data;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.era.CryoEra;
import com.trisolaris.era.StableEra;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * World-level persistent state stored on Overworld DimensionDataStorage.
 * Holds era clock, chaos waves, single-star/chaos-lock endgame flags, remote outpost registry,
 * compute network registry, shelter/thermal zones, shared research progress, and temporary world blocks.
 */
public class EraSavedData extends SavedData {
    public static final String DATA_NAME = "trisolaris_eras_world";
    public static final float HARD_MAX_CHAOS = 100.0f;
    public static final ResourceLocation RESEARCH_UNIFIED_FIELD =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "unified_field_theory");
    public static final ResourceLocation RESEARCH_STELLAR_FORECAST =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "stellar_forecast");
    public static final ResourceLocation RESEARCH_SILICON_COMPUTE =
            ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "silicon_compute");

    public static final int PRECISION_BLIND = 0;
    public static final int PRECISION_COARSE = 1;
    public static final int PRECISION_MINUTE = 2;
    public static final int PRECISION_EXACT = 3;
    public static final int PRECISION_ETERNAL = 4;

    public static final int DURATION_CLASS_HIDDEN = 0;
    public static final int DURATION_CLASS_SHORT = 1;
    public static final int DURATION_CLASS_NORMAL = 2;
    public static final int DURATION_CLASS_LONG = 3;

    public static final SavedData.Factory<EraSavedData> FACTORY = new SavedData.Factory<>(
            EraSavedData::new,
            EraSavedData::load
    );

    // Core world clock & sky
    private ResourceLocation currentEraId;
    private ResourceLocation nextEraId;
    private int remainingTicks;
    private int totalEraTicks;
    private int nextEraDurationTicks;
    private boolean omenAlertSent;
    private float chaosLevel;
    private boolean firstStableEra;
    private boolean chaosLockBroken;
    private boolean singleStarMode;
    private boolean singleStarTempOverride;
    private int fastForwardTicks;
    private int greatRipTicks;
    private int astralDecodeProgress; // 0..100
    private boolean forecastDecoded;
    private float lastChaosDelta;

    // Registries for offline-capable simulation & global telemetry
    private final Map<BlockPos, OutpostRecord> outposts = new LinkedHashMap<>();
    private final Map<BlockPos, ComputeNodeRecord> computeNodes = new LinkedHashMap<>();
    private final Map<BlockPos, ShelterZoneRecord> shelterZones = new LinkedHashMap<>();
    private final Map<BlockPos, ThermalZoneRecord> thermalZones = new LinkedHashMap<>();
    private final Map<BlockPos, MaintainerZoneRecord> maintainerZones = new LinkedHashMap<>();

    // Shared research state
    private final Set<ResourceLocation> unlockedResearch = new LinkedHashSet<>();
    @Nullable
    private ResourceLocation activeResearchId;
    private final int[] activeMatrixSubmitted = new int[5];
    private int activeComputeProgress;

    // Temporary world cleanup & global structure trackers (dimension-aware)
    private final Set<GlobalPos> brittleObsidianPositions = new LinkedHashSet<>();
    private final Set<GlobalPos> skyDebrisPositions = new LinkedHashSet<>();
    private final Set<GlobalPos> chaosOrreries = new LinkedHashSet<>();
    private final Set<GlobalPos> stellarManipulators = new LinkedHashSet<>();

    public EraSavedData() {
        this.currentEraId = StableEra.ID;
        this.nextEraId = CryoEra.ID;
        this.firstStableEra = true;
        int initialDuration = (int) Math.round(ServerConfig.getStableEraDurationTicks() * ServerConfig.getFirstStableEraMultiplier());
        this.remainingTicks = Math.max(100, initialDuration);
        this.totalEraTicks = Math.max(100, initialDuration);
        this.nextEraDurationTicks = 0;
        this.omenAlertSent = false;
        this.chaosLevel = 0.0f;
        this.chaosLockBroken = false;
        this.singleStarMode = false;
        this.singleStarTempOverride = false;
        this.fastForwardTicks = 0;
        this.greatRipTicks = 0;
        this.astralDecodeProgress = 0;
        this.forecastDecoded = false;
    }

    public static EraSavedData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static EraSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        EraSavedData data = new EraSavedData();
        if (tag.contains("currentEraId")) {
            ResourceLocation parsed = ResourceLocation.tryParse(tag.getString("currentEraId"));
            if (parsed != null) data.currentEraId = parsed;
        }
        if (tag.contains("nextEraId")) {
            ResourceLocation parsed = ResourceLocation.tryParse(tag.getString("nextEraId"));
            if (parsed != null) data.nextEraId = parsed;
        }
        if (tag.contains("totalEraTicks")) data.totalEraTicks = Math.max(1, tag.getInt("totalEraTicks"));
        if (tag.contains("remainingTicks")) data.remainingTicks = Math.max(0, tag.getInt("remainingTicks"));
        if (tag.contains("nextEraDurationTicks")) data.nextEraDurationTicks = Math.max(0, tag.getInt("nextEraDurationTicks"));
        if (tag.contains("omenAlertSent")) data.omenAlertSent = tag.getBoolean("omenAlertSent");
        if (tag.contains("firstStableEra")) data.firstStableEra = tag.getBoolean("firstStableEra");
        if (tag.contains("chaosLockBroken")) data.chaosLockBroken = tag.getBoolean("chaosLockBroken");
        if (tag.contains("singleStarMode")) data.singleStarMode = tag.getBoolean("singleStarMode");
        if (tag.contains("singleStarTempOverride")) data.singleStarTempOverride = data.singleStarMode && tag.getBoolean("singleStarTempOverride");
        if (tag.contains("chaosLevel")) {
            float max = data.chaosLockBroken ? HARD_MAX_CHAOS : ServerConfig.getNaturalChaosCap();
            data.chaosLevel = Mth.clamp(tag.getFloat("chaosLevel"), 0.0f, max);
        }
        if (tag.contains("fastForwardTicks")) data.fastForwardTicks = Math.max(0, tag.getInt("fastForwardTicks"));
        if (tag.contains("greatRipTicks")) data.greatRipTicks = Math.max(0, tag.getInt("greatRipTicks"));
        if (tag.contains("astralDecodeProgress")) data.astralDecodeProgress = Mth.clamp(tag.getInt("astralDecodeProgress"), 0, 100);
        if (tag.contains("forecastDecoded")) data.forecastDecoded = tag.getBoolean("forecastDecoded");
        if (tag.contains("lastChaosDelta")) data.lastChaosDelta = tag.getFloat("lastChaosDelta");

        // Outposts
        ListTag outpostList = tag.getList("outposts", Tag.TAG_COMPOUND);
        for (int i = 0; i < outpostList.size(); i++) {
            OutpostRecord rec = OutpostRecord.load(outpostList.getCompound(i));
            data.outposts.put(rec.pos, rec);
        }

        // Compute nodes
        ListTag computeList = tag.getList("computeNodes", Tag.TAG_COMPOUND);
        for (int i = 0; i < computeList.size(); i++) {
            ComputeNodeRecord rec = ComputeNodeRecord.load(computeList.getCompound(i));
            data.computeNodes.put(rec.pos, rec);
        }

        // Shelter zones
        ListTag shelterList = tag.getList("shelterZones", Tag.TAG_COMPOUND);
        for (int i = 0; i < shelterList.size(); i++) {
            ShelterZoneRecord rec = ShelterZoneRecord.load(shelterList.getCompound(i));
            data.shelterZones.put(rec.pos, rec);
        }

        // Thermal zones
        ListTag thermalList = tag.getList("thermalZones", Tag.TAG_COMPOUND);
        for (int i = 0; i < thermalList.size(); i++) {
            ThermalZoneRecord rec = ThermalZoneRecord.load(thermalList.getCompound(i));
            data.thermalZones.put(rec.pos, rec);
        }

        // Maintainer zones
        ListTag maintList = tag.getList("maintainerZones", Tag.TAG_COMPOUND);
        for (int i = 0; i < maintList.size(); i++) {
            MaintainerZoneRecord rec = MaintainerZoneRecord.load(maintList.getCompound(i));
            data.maintainerZones.put(rec.pos, rec);
        }

        // Research
        ListTag resList = tag.getList("unlockedResearch", Tag.TAG_STRING);
        for (int i = 0; i < resList.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(resList.getString(i));
            if (id != null) data.unlockedResearch.add(id);
        }
        if (tag.contains("activeResearchId")) {
            data.activeResearchId = ResourceLocation.tryParse(tag.getString("activeResearchId"));
        }
        int[] submitted = tag.getIntArray("activeMatrixSubmitted");
        for (int i = 0; i < Math.min(5, submitted.length); i++) {
            data.activeMatrixSubmitted[i] = Math.max(0, submitted[i]);
        }
        data.activeComputeProgress = Math.max(0, tag.getInt("activeComputeProgress"));

        // Temporary blocks & structure trackers (supports both dimension-aware compound lists and legacy overworld long arrays)
        boolean migratedLegacy = loadGlobalPosSet(tag, "brittleObsidian", data.brittleObsidianPositions);
        migratedLegacy |= loadGlobalPosSet(tag, "skyDebris", data.skyDebrisPositions);
        loadGlobalPosSet(tag, "chaosOrreries", data.chaosOrreries);
        loadGlobalPosSet(tag, "stellarManipulators", data.stellarManipulators);
        if (migratedLegacy) {
            data.setDirty();
        }

        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("currentEraId", this.currentEraId.toString());
        tag.putString("nextEraId", this.nextEraId.toString());
        tag.putInt("remainingTicks", this.remainingTicks);
        tag.putInt("totalEraTicks", this.totalEraTicks);
        tag.putInt("nextEraDurationTicks", this.nextEraDurationTicks);
        tag.putBoolean("omenAlertSent", this.omenAlertSent);
        tag.putFloat("chaosLevel", this.chaosLevel);
        tag.putBoolean("firstStableEra", this.firstStableEra);
        tag.putBoolean("chaosLockBroken", this.chaosLockBroken);
        tag.putBoolean("singleStarMode", this.singleStarMode);
        tag.putBoolean("singleStarTempOverride", this.singleStarTempOverride);
        tag.putInt("fastForwardTicks", this.fastForwardTicks);
        tag.putInt("greatRipTicks", this.greatRipTicks);
        tag.putInt("astralDecodeProgress", this.astralDecodeProgress);
        tag.putBoolean("forecastDecoded", this.forecastDecoded);
        tag.putFloat("lastChaosDelta", this.lastChaosDelta);

        ListTag outpostList = new ListTag();
        for (OutpostRecord rec : this.outposts.values()) outpostList.add(rec.save());
        tag.put("outposts", outpostList);

        ListTag computeList = new ListTag();
        for (ComputeNodeRecord rec : this.computeNodes.values()) computeList.add(rec.save());
        tag.put("computeNodes", computeList);

        ListTag shelterList = new ListTag();
        for (ShelterZoneRecord rec : this.shelterZones.values()) shelterList.add(rec.save());
        tag.put("shelterZones", shelterList);

        ListTag thermalList = new ListTag();
        for (ThermalZoneRecord rec : this.thermalZones.values()) thermalList.add(rec.save());
        tag.put("thermalZones", thermalList);

        ListTag maintList = new ListTag();
        for (MaintainerZoneRecord rec : this.maintainerZones.values()) maintList.add(rec.save());
        tag.put("maintainerZones", maintList);

        ListTag resList = new ListTag();
        for (ResourceLocation id : this.unlockedResearch) {
            resList.add(net.minecraft.nbt.StringTag.valueOf(id.toString()));
        }
        tag.put("unlockedResearch", resList);
        if (this.activeResearchId != null) {
            tag.putString("activeResearchId", this.activeResearchId.toString());
        }
        tag.putIntArray("activeMatrixSubmitted", this.activeMatrixSubmitted.clone());
        tag.putInt("activeComputeProgress", this.activeComputeProgress);

        tag.put("brittleObsidian", saveGlobalPosSet(this.brittleObsidianPositions));
        tag.put("skyDebris", saveGlobalPosSet(this.skyDebrisPositions));
        tag.put("chaosOrreries", saveGlobalPosSet(this.chaosOrreries));
        tag.put("stellarManipulators", saveGlobalPosSet(this.stellarManipulators));
        return tag;
    }

    private static boolean loadGlobalPosSet(CompoundTag tag, String key, Set<GlobalPos> target) {
        if (tag.contains(key, Tag.TAG_LONG_ARRAY)) {
            for (long packed : tag.getLongArray(key)) {
                target.add(GlobalPos.of(Level.OVERWORLD, BlockPos.of(packed)));
            }
            return true;
        }
        if (tag.contains(key, Tag.TAG_LIST)) {
            ListTag list = tag.getList(key, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i);
                if (!entry.contains("pos", Tag.TAG_ANY_NUMERIC)) {
                    continue;
                }
                if (entry.contains("dim") && !entry.contains("dim", Tag.TAG_STRING)) {
                    continue;
                }
                BlockPos pos = BlockPos.of(entry.getLong("pos"));
                String dimStr = entry.getString("dim");
                ResourceKey<Level> dimKey;
                if (dimStr.isEmpty()) {
                    dimKey = Level.OVERWORLD;
                } else {
                    ResourceLocation dimId = ResourceLocation.tryParse(dimStr);
                    if (dimId == null) {
                        continue;
                    }
                    dimKey = ResourceKey.create(Registries.DIMENSION, dimId);
                }
                target.add(GlobalPos.of(dimKey, pos));
            }
        }
        return false;
    }

    private static ListTag saveGlobalPosSet(Set<GlobalPos> entries) {
        ListTag list = new ListTag();
        for (GlobalPos gp : entries) {
            CompoundTag entry = new CompoundTag();
            entry.putString("dim", gp.dimension().location().toString());
            entry.putLong("pos", gp.pos().asLong());
            list.add(entry);
        }
        return list;
    }

    // ===== Era & Chaos Accessors =====

    public ResourceLocation getCurrentEraId() { return this.currentEraId; }
    public void setCurrentEraId(ResourceLocation id) { this.currentEraId = id; setDirty(); }

    public ResourceLocation getNextEraId() { return this.nextEraId; }
    public void setNextEraId(ResourceLocation id) { this.nextEraId = id; setDirty(); }

    public int getRemainingTicks() { return this.remainingTicks; }
    public void setRemainingTicks(int ticks) { this.remainingTicks = Math.max(0, ticks); setDirty(); }

    public int getTotalEraTicks() { return this.totalEraTicks; }
    public void setTotalEraTicks(int ticks) { this.totalEraTicks = Math.max(1, ticks); setDirty(); }

    public int getNextEraDurationTicks() { return this.nextEraDurationTicks; }
    public void setNextEraDurationTicks(int ticks) { this.nextEraDurationTicks = Math.max(0, ticks); setDirty(); }

    public boolean isOmenAlertSent() { return this.omenAlertSent; }
    public void setOmenAlertSent(boolean sent) { this.omenAlertSent = sent; setDirty(); }

    /**
     * Clamped astronomical omen window (30s..90s, capped at half the era for ultra-short custom configs).
     */
    public static int computeOmenWindowTicks(int totalEraTicks) {
        if (totalEraTicks <= 0) {
            return 0;
        }
        int tenPct = Math.round(totalEraTicks * 0.10f);
        int clamped = Mth.clamp(tenPct, 600, 1800);
        return Math.min(clamped, Math.max(1, totalEraTicks / 2));
    }

    /**
     * Computes server-authoritative calendar display precision (0=Blind .. 4=Eternal)
     * tied to world mode, cycle astral decoding, and unlocked research tier.
     */
    public static int computeCalendarPrecision(EraSavedData data) {
        if (data.isSingleStarMode() && !data.isSingleStarTempOverride()) {
            return PRECISION_ETERNAL;
        }
        if (data.isSingleStarMode() && data.isSingleStarTempOverride()) {
            return PRECISION_EXACT;
        }
        ServerConfig.CalendarFogMode mode = ServerConfig.getCalendarFogMode();
        if (mode == ServerConfig.CalendarFogMode.OFF) {
            return PRECISION_EXACT;
        }
        if (data.isFirstStableEra() && ServerConfig.exemptFirstStableEraFromFog()) {
            return PRECISION_EXACT;
        }
        if (data.isCycleDecoded() || data.isResearchUnlocked(RESEARCH_UNIFIED_FIELD)) {
            return PRECISION_EXACT;
        }
        if (mode == ServerConfig.CalendarFogMode.T1_UNLOCK) {
            return data.isResearchUnlocked(RESEARCH_STELLAR_FORECAST) ? PRECISION_EXACT : PRECISION_BLIND;
        }
        // PROGRESSIVE tech-linked calendar ladder
        if (data.isResearchUnlocked(RESEARCH_SILICON_COMPUTE)) {
            return PRECISION_MINUTE;
        }
        if (data.isResearchUnlocked(RESEARCH_STELLAR_FORECAST)) {
            return PRECISION_COARSE;
        }
        return PRECISION_BLIND;
    }

    /**
     * Computes T4 Unified Field upcoming era length classification (0=Hidden, 1=Short, 2=Normal, 3=Long).
     */
    public static int computeNextDurationClass(EraSavedData data) {
        if (data.isSingleStarMode()
                || !ServerConfig.randomizeEraDurations()
                || !data.isResearchUnlocked(RESEARCH_UNIFIED_FIELD)) {
            return DURATION_CLASS_HIDDEN;
        }
        int nextTicks = data.getNextEraDurationTicks();
        int baseTicks = com.trisolaris.era.EraRegistry.getOrDefault(data.getNextEraId()).getDefaultDurationTicks();
        if (nextTicks <= 0 || baseTicks <= 0) {
            return DURATION_CLASS_NORMAL;
        }
        double ratio = nextTicks / (double) baseTicks;
        if (ratio <= 0.78) return DURATION_CLASS_SHORT;
        if (ratio >= 1.22) return DURATION_CLASS_LONG;
        return DURATION_CLASS_NORMAL;
    }

    public float getChaosCap() {
        return this.chaosLockBroken ? HARD_MAX_CHAOS : ServerConfig.getNaturalChaosCap();
    }

    public float getChaosLevel() { return this.chaosLevel; }
    public float getLastChaosDelta() { return this.lastChaosDelta; }
    public void setChaosLevel(float value) {
        this.chaosLevel = Mth.clamp(value, 0.0f, getChaosCap());
        setDirty();
    }
    public void addChaosLevel(float delta) {
        if (Math.abs(delta) > 0.01f) {
            this.lastChaosDelta = delta;
        }
        setChaosLevel(this.chaosLevel + delta);
    }

    public boolean hasActiveOrrery() { return !this.chaosOrreries.isEmpty(); }
    public void addChaosOrrery(ResourceKey<Level> dim, BlockPos pos) {
        if (this.chaosOrreries.add(GlobalPos.of(dim, pos.immutable()))) setDirty();
    }
    public void removeChaosOrrery(ResourceKey<Level> dim, BlockPos pos) {
        if (this.chaosOrreries.remove(GlobalPos.of(dim, pos))) setDirty();
    }

    public Set<GlobalPos> getStellarManipulators() { return Collections.unmodifiableSet(this.stellarManipulators); }
    public void addStellarManipulator(ResourceKey<Level> dim, BlockPos pos) {
        if (this.stellarManipulators.add(GlobalPos.of(dim, pos.immutable()))) setDirty();
    }
    public void removeStellarManipulator(ResourceKey<Level> dim, BlockPos pos) {
        if (this.stellarManipulators.remove(GlobalPos.of(dim, pos))) setDirty();
    }

    public Map<BlockPos, MaintainerZoneRecord> getMaintainerZones() { return this.maintainerZones; }
    public void putMaintainerZone(MaintainerZoneRecord rec) { this.maintainerZones.put(rec.pos.immutable(), rec); setDirty(); }
    public void removeMaintainerZone(BlockPos pos) {
        if (this.maintainerZones.remove(pos) != null) setDirty();
    }

    public boolean isMinerProtectedByAutoMaintainer(ResourceLocation dim, BlockPos pos) {
        String dimStr = dim.toString();
        for (MaintainerZoneRecord z : this.maintainerZones.values()) {
            if (z.active && z.dimension.equals(dimStr)) {
                if (z.pos.distSqr(pos) <= (double) z.radius * z.radius) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isFirstStableEra() { return this.firstStableEra; }
    public void setFirstStableEra(boolean value) { this.firstStableEra = value; setDirty(); }

    public boolean isChaosLockBroken() { return this.chaosLockBroken; }
    public void setChaosLockBroken(boolean broken) { this.chaosLockBroken = broken; setDirty(); }

    public boolean isSingleStarMode() { return this.singleStarMode; }
    public void setSingleStarMode(boolean singleStar) {
        this.singleStarMode = singleStar;
        if (!singleStar) {
            this.singleStarTempOverride = false;
        }
        setDirty();
    }

    public boolean isSingleStarTempOverride() { return this.singleStarTempOverride; }
    public void setSingleStarTempOverride(boolean override) {
        this.singleStarTempOverride = this.singleStarMode && override;
        setDirty();
    }

    public int getFastForwardTicks() { return this.fastForwardTicks; }
    public void setFastForwardTicks(int ticks) { this.fastForwardTicks = Math.max(0, ticks); setDirty(); }
    public boolean isFastForwardActive() { return this.fastForwardTicks > 0; }

    public int getGreatRipTicks() { return this.greatRipTicks; }
    public void setGreatRipTicks(int ticks) { this.greatRipTicks = Math.max(0, ticks); setDirty(); }
    public boolean isGreatRipActive() { return this.greatRipTicks > 0; }

    public int getAstralDecodeProgress() { return this.astralDecodeProgress; }
    public void setAstralDecodeProgress(int progress) { this.astralDecodeProgress = Mth.clamp(progress, 0, 100); setDirty(); }

    /** Whether the current era's per-cycle astral decoding (0..100%) has finished. */
    public boolean isCycleDecoded() {
        return this.forecastDecoded;
    }

    /** Whether players can see the next era forecast (decoded this cycle, T1 stellar_forecast, or T4 unified_field_theory). */
    public boolean isForecastVisible() {
        return this.forecastDecoded
                || isResearchUnlocked(RESEARCH_STELLAR_FORECAST)
                || isResearchUnlocked(RESEARCH_UNIFIED_FIELD);
    }

    /** Backwards-compatible alias for {@link #isForecastVisible()}. */
    public boolean isForecastDecoded() {
        return isForecastVisible();
    }
    public void setForecastDecoded(boolean decoded) { this.forecastDecoded = decoded; setDirty(); }

    // ===== Outpost Registry =====

    public Map<BlockPos, OutpostRecord> getOutposts() { return this.outposts; }
    public void putOutpost(OutpostRecord rec) { this.outposts.put(rec.pos.immutable(), rec); setDirty(); }
    public void removeOutpost(BlockPos pos) {
        if (this.outposts.remove(pos) != null) setDirty();
    }
    public int getOutpostAlertCount() {
        int count = 0;
        for (OutpostRecord rec : this.outposts.values()) {
            if (rec.fault.isFaulted()) count++;
        }
        return count;
    }

    // ===== Compute Network =====

    public Map<BlockPos, ComputeNodeRecord> getComputeNodes() { return this.computeNodes; }
    public void putComputeNode(ComputeNodeRecord rec) { this.computeNodes.put(rec.pos.immutable(), rec); setDirty(); }
    public void removeComputeNode(BlockPos pos) {
        if (this.computeNodes.remove(pos) != null) setDirty();
    }

    public int getTotalFlops() {
        int sum = 0;
        for (ComputeNodeRecord rec : this.computeNodes.values()) {
            if (rec.active) sum += Math.max(0, rec.flops);
        }
        if (isResearchUnlocked(RESEARCH_UNIFIED_FIELD)) {
            sum = (int) Math.round(sum * 1.20);
        }
        return sum;
    }

    public int getActiveRackCount() {
        int count = 0;
        for (ComputeNodeRecord rec : this.computeNodes.values()) {
            if (rec.active && !rec.isElectronic) count++;
        }
        return count;
    }

    public int getActiveSupercomputerCount() {
        int count = 0;
        for (ComputeNodeRecord rec : this.computeNodes.values()) {
            if (rec.active && rec.isElectronic) count++;
        }
        return count;
    }

    public boolean hasAnyCartographer() {
        for (ComputeNodeRecord rec : this.computeNodes.values()) {
            if (rec.active && rec.hasCartographer) return true;
        }
        return false;
    }

    // ===== Shelter & Thermal Zones =====

    public Map<BlockPos, ShelterZoneRecord> getShelterZones() { return this.shelterZones; }
    public void putShelterZone(ShelterZoneRecord rec) { this.shelterZones.put(rec.pos.immutable(), rec); setDirty(); }
    public void removeShelterZone(BlockPos pos) {
        if (this.shelterZones.remove(pos) != null) setDirty();
    }

    public boolean isInsideActiveShelter(ResourceLocation dim, BlockPos pos) {
        String dimStr = dim.toString();
        for (ShelterZoneRecord z : this.shelterZones.values()) {
            if (z.active && z.dimension.equals(dimStr)) {
                double distSq = z.pos.distSqr(pos);
                if (distSq <= (double) z.radius * z.radius) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isMinerProtectedByShelter(ResourceLocation dim, BlockPos pos) {
        String dimStr = dim.toString();
        for (ShelterZoneRecord z : this.shelterZones.values()) {
            if (z.active && z.protectsMiners && z.dimension.equals(dimStr)) {
                if (z.pos.distSqr(pos) <= (double) z.radius * z.radius) {
                    return true;
                }
            }
        }
        return false;
    }

    public Map<BlockPos, ThermalZoneRecord> getThermalZones() { return this.thermalZones; }
    public void putThermalZone(ThermalZoneRecord rec) { this.thermalZones.put(rec.pos.immutable(), rec); setDirty(); }
    public void removeThermalZone(BlockPos pos) {
        if (this.thermalZones.remove(pos) != null) setDirty();
    }

    public boolean isInsideActiveThermalZone(ResourceLocation dim, BlockPos pos, boolean wantHeating) {
        String dimStr = dim.toString();
        for (ThermalZoneRecord z : this.thermalZones.values()) {
            if (z.active && z.heatingMode == wantHeating && z.dimension.equals(dimStr)) {
                if (z.pos.distSqr(pos) <= (double) z.radius * z.radius) {
                    return true;
                }
            }
        }
        return false;
    }

    // ===== Research Progress =====

    public Set<ResourceLocation> getUnlockedResearch() {
        return Collections.unmodifiableSet(this.unlockedResearch);
    }

    public boolean isResearchUnlocked(ResourceLocation id) {
        return this.unlockedResearch.contains(id);
    }

    public boolean unlockResearch(ResourceLocation id) {
        boolean added = this.unlockedResearch.add(id);
        if (id.equals(this.activeResearchId)) {
            clearActiveResearch();
        }
        if (added) setDirty();
        return added;
    }

    public void resetAllResearch() {
        this.unlockedResearch.clear();
        clearActiveResearch();
        setDirty();
    }

    @Nullable
    public ResourceLocation getActiveResearchId() { return this.activeResearchId; }

    public void setActiveResearch(@Nullable ResourceLocation id) {
        if ((id == null && this.activeResearchId == null) || (id != null && id.equals(this.activeResearchId))) {
            return;
        }
        this.activeResearchId = id;
        for (int i = 0; i < 5; i++) this.activeMatrixSubmitted[i] = 0;
        this.activeComputeProgress = 0;
        setDirty();
    }

    public void clearActiveResearch() {
        this.activeResearchId = null;
        for (int i = 0; i < 5; i++) this.activeMatrixSubmitted[i] = 0;
        this.activeComputeProgress = 0;
        setDirty();
    }

    public int[] getActiveMatrixSubmitted() { return this.activeMatrixSubmitted; }

    public void addMatrixSubmitted(int colorIndex, int count) {
        if (colorIndex >= 0 && colorIndex < 5 && count > 0) {
            this.activeMatrixSubmitted[colorIndex] += count;
            setDirty();
        }
    }

    public int getActiveComputeProgress() { return this.activeComputeProgress; }
    public void addActiveComputeProgress(int amount) {
        if (amount > 0) {
            this.activeComputeProgress += amount;
            setDirty();
        }
    }

    // ===== Temporary World Block Trackers =====

    public Set<GlobalPos> getBrittleObsidianPositions() {
        return Collections.unmodifiableSet(this.brittleObsidianPositions);
    }
    public void trackBrittleObsidian(ResourceKey<Level> dimension, BlockPos pos) {
        if (this.brittleObsidianPositions.add(GlobalPos.of(dimension, pos.immutable()))) setDirty();
    }
    public void untrackBrittleObsidian(ResourceKey<Level> dimension, BlockPos pos) {
        if (this.brittleObsidianPositions.remove(GlobalPos.of(dimension, pos.immutable()))) setDirty();
    }
    public void untrackBrittleObsidian(GlobalPos pos) {
        if (this.brittleObsidianPositions.remove(pos)) setDirty();
    }

    public Set<GlobalPos> getSkyDebrisPositions() {
        return Collections.unmodifiableSet(this.skyDebrisPositions);
    }
    public void trackSkyDebris(ResourceKey<Level> dimension, Collection<BlockPos> positions) {
        boolean changed = false;
        for (BlockPos p : positions) {
            changed |= this.skyDebrisPositions.add(GlobalPos.of(dimension, p.immutable()));
        }
        if (changed) setDirty();
    }
    public void untrackSkyDebris(ResourceKey<Level> dimension, BlockPos pos) {
        if (this.skyDebrisPositions.remove(GlobalPos.of(dimension, pos.immutable()))) setDirty();
    }
    public void untrackSkyDebris(GlobalPos pos) {
        if (this.skyDebrisPositions.remove(pos)) setDirty();
    }
    public void clearSkyDebrisTracking() {
        if (!this.skyDebrisPositions.isEmpty()) {
            this.skyDebrisPositions.clear();
            setDirty();
        }
    }

    // ===== Nested Data Records =====

    public static final class OutpostRecord {
        public final BlockPos pos;
        public final String dimension;
        public String name;
        public String crystalItemId;
        public OutpostFault fault;
        public boolean overclocked;
        public boolean hasBaseBonus;
        public int pendingCrystals;
        public int pendingRoche;
        public long lastLoadedTick;
        public int tier;

        public OutpostRecord(BlockPos pos, String dimension, String name, String crystalItemId,
                             OutpostFault fault, boolean overclocked, boolean hasBaseBonus,
                             int pendingCrystals, int pendingRoche, long lastLoadedTick) {
            this(pos, dimension, name, crystalItemId, fault, overclocked, hasBaseBonus,
                    pendingCrystals, pendingRoche, lastLoadedTick, 1);
        }

        public OutpostRecord(BlockPos pos, String dimension, String name, String crystalItemId,
                             OutpostFault fault, boolean overclocked, boolean hasBaseBonus,
                             int pendingCrystals, int pendingRoche, long lastLoadedTick, int tier) {
            this.pos = pos.immutable();
            this.dimension = dimension;
            this.name = name;
            this.crystalItemId = crystalItemId;
            this.fault = fault;
            this.overclocked = overclocked;
            this.hasBaseBonus = hasBaseBonus;
            this.pendingCrystals = pendingCrystals;
            this.pendingRoche = pendingRoche;
            this.lastLoadedTick = lastLoadedTick;
            this.tier = Mth.clamp(tier, 1, 3);
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", pos.asLong());
            t.putString("dim", dimension);
            t.putString("name", name);
            t.putString("crystal", crystalItemId);
            t.putInt("fault", fault.id());
            t.putBoolean("oc", overclocked);
            t.putBoolean("base", hasBaseBonus);
            t.putInt("pend", pendingCrystals);
            t.putInt("pendRoche", pendingRoche);
            t.putLong("lastTick", lastLoadedTick);
            t.putInt("tier", tier);
            return t;
        }

        public static OutpostRecord load(CompoundTag t) {
            return new OutpostRecord(
                    BlockPos.of(t.getLong("pos")),
                    t.getString("dim"),
                    t.getString("name"),
                    t.getString("crystal"),
                    OutpostFault.byId(t.getInt("fault")),
                    t.getBoolean("oc"),
                    t.getBoolean("base"),
                    t.getInt("pend"),
                    t.getInt("pendRoche"),
                    t.getLong("lastTick"),
                    t.contains("tier") ? t.getInt("tier") : 1
            );
        }
    }

    public static final class ComputeNodeRecord {
        public final BlockPos pos;
        public final String dimension;
        public int flops;
        public boolean isElectronic;
        public boolean hasCartographer;
        public boolean active;

        public ComputeNodeRecord(BlockPos pos, String dimension, int flops, boolean isElectronic, boolean hasCartographer, boolean active) {
            this.pos = pos.immutable();
            this.dimension = dimension;
            this.flops = flops;
            this.isElectronic = isElectronic;
            this.hasCartographer = hasCartographer;
            this.active = active;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", pos.asLong());
            t.putString("dim", dimension);
            t.putInt("flops", flops);
            t.putBoolean("elec", isElectronic);
            t.putBoolean("carto", hasCartographer);
            t.putBoolean("active", active);
            return t;
        }

        public static ComputeNodeRecord load(CompoundTag t) {
            return new ComputeNodeRecord(
                    BlockPos.of(t.getLong("pos")),
                    t.getString("dim"),
                    t.getInt("flops"),
                    t.getBoolean("elec"),
                    t.getBoolean("carto"),
                    t.getBoolean("active")
            );
        }
    }

    public static final class ShelterZoneRecord {
        public final BlockPos pos;
        public final String dimension;
        public int radius;
        public boolean active;
        public boolean protectsMiners;

        public ShelterZoneRecord(BlockPos pos, String dimension, int radius, boolean active, boolean protectsMiners) {
            this.pos = pos.immutable();
            this.dimension = dimension;
            this.radius = radius;
            this.active = active;
            this.protectsMiners = protectsMiners;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", pos.asLong());
            t.putString("dim", dimension);
            t.putInt("r", radius);
            t.putBoolean("active", active);
            t.putBoolean("pm", protectsMiners);
            return t;
        }

        public static ShelterZoneRecord load(CompoundTag t) {
            return new ShelterZoneRecord(
                    BlockPos.of(t.getLong("pos")),
                    t.getString("dim"),
                    t.getInt("r"),
                    t.getBoolean("active"),
                    t.getBoolean("pm")
            );
        }
    }

    public static final class ThermalZoneRecord {
        public final BlockPos pos;
        public final String dimension;
        public int radius;
        public boolean heatingMode;
        public boolean active;

        public ThermalZoneRecord(BlockPos pos, String dimension, int radius, boolean heatingMode, boolean active) {
            this.pos = pos.immutable();
            this.dimension = dimension;
            this.radius = radius;
            this.heatingMode = heatingMode;
            this.active = active;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", pos.asLong());
            t.putString("dim", dimension);
            t.putInt("r", radius);
            t.putBoolean("heat", heatingMode);
            t.putBoolean("active", active);
            return t;
        }

        public static ThermalZoneRecord load(CompoundTag t) {
            return new ThermalZoneRecord(
                    BlockPos.of(t.getLong("pos")),
                    t.getString("dim"),
                    t.getInt("r"),
                    t.getBoolean("heat"),
                    t.getBoolean("active")
            );
        }
    }

    public static final class MaintainerZoneRecord {
        public final BlockPos pos;
        public final String dimension;
        public int radius;
        public boolean active;

        public MaintainerZoneRecord(BlockPos pos, String dimension, int radius, boolean active) {
            this.pos = pos.immutable();
            this.dimension = dimension;
            this.radius = radius;
            this.active = active;
        }

        public CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", pos.asLong());
            t.putString("dim", dimension);
            t.putInt("r", radius);
            t.putBoolean("active", active);
            return t;
        }

        public static MaintainerZoneRecord load(CompoundTag t) {
            return new MaintainerZoneRecord(
                    BlockPos.of(t.getLong("pos")),
                    t.getString("dim"),
                    t.getInt("r"),
                    t.getBoolean("active")
            );
        }
    }
}
