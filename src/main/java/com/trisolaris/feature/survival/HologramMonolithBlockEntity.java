package com.trisolaris.feature.survival;

import com.mojang.math.Transformation;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.EraRegistry;
import com.trisolaris.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

public class HologramMonolithBlockEntity extends BlockEntity {
    public static final String MONOLITH_TAG = "trisolaris_hologram_monolith";
    private static final String OWNER_POS_KEY = "TrisolarisMonolithPos";

    @Nullable
    private UUID displayUuid;

    public HologramMonolithBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HOLOGRAM_MONOLITH.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HologramMonolithBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (sl.getGameTime() % 20 != 0) return;

        Display.TextDisplay display = be.getOrCreateDisplay(sl);
        if (display == null) return;

        EraSavedData data = EraSavedData.get(sl.getServer().overworld());
        Component eraName = EraRegistry.getOrDefault(data.getCurrentEraId()).getDisplayName();
        Component nextName = data.isForecastVisible()
                ? EraRegistry.getOrDefault(data.getNextEraId()).getDisplayName()
                : Component.translatable("era.trisolaris_eras.unknown");
        if (data.isForecastVisible()) {
            int durClass = EraSavedData.computeNextDurationClass(data);
            if (durClass == EraSavedData.DURATION_CLASS_SHORT) {
                nextName = nextName.copy().append(Component.translatable("gui.trisolaris_eras.almanac.overview.dur_short"));
            } else if (durClass == EraSavedData.DURATION_CLASS_NORMAL) {
                nextName = nextName.copy().append(Component.translatable("gui.trisolaris_eras.almanac.overview.dur_normal"));
            } else if (durClass == EraSavedData.DURATION_CLASS_LONG) {
                nextName = nextName.copy().append(Component.translatable("gui.trisolaris_eras.almanac.overview.dur_long"));
            }
        }

        int rem = data.getRemainingTicks();
        int tot = Math.max(1, data.getTotalEraTicks());
        int precision = EraSavedData.computeCalendarPrecision(data);
        int omenWindow = EraSavedData.computeOmenWindowTicks(tot);
        boolean inOmen = (!data.isSingleStarMode() || data.isSingleStarTempOverride()) && omenWindow > 0 && rem <= omenWindow;
        boolean chaosUnlocked = !ServerConfig.requireOrreryForChaosHud() || data.hasActiveOrrery();

        Component timeComp;
        switch (precision) {
            case EraSavedData.PRECISION_ETERNAL -> timeComp = Component.literal("∞").withStyle(ChatFormatting.GOLD);
            case EraSavedData.PRECISION_EXACT -> {
                int totalSec = Math.max(0, rem / 20);
                timeComp = Component.literal(String.format("%02d:%02d", totalSec / 60, totalSec % 60));
            }
            case EraSavedData.PRECISION_MINUTE -> {
                if (rem <= 2400) {
                    int totalSec = Math.max(0, rem / 20);
                    timeComp = Component.literal(String.format("%02d:%02d", totalSec / 60, totalSec % 60));
                } else {
                    int mins = Math.max(2, (rem + 600) / 1200);
                    timeComp = Component.literal("≈" + mins + "m").withStyle(ChatFormatting.AQUA);
                }
            }
            case EraSavedData.PRECISION_COARSE -> {
                String bucket = rem < 1200 ? "<1m" : (rem < 2400 ? "<2m" : (rem < 6000 ? "2-5m" : (rem < 12000 ? "5-10m" : ">10m")));
                timeComp = Component.literal(bucket).withStyle(inOmen ? ChatFormatting.RED : ChatFormatting.YELLOW);
            }
            default -> {
                if (inOmen) {
                    timeComp = Component.translatable("hud.trisolaris_eras.timer_imminent").withStyle(ChatFormatting.RED);
                } else if (chaosUnlocked) {
                    float ratio = rem / (float) tot;
                    String phaseKey = ratio > 0.66f ? "hologram.trisolaris_eras.phase_early"
                            : (ratio > 0.30f ? "hologram.trisolaris_eras.phase_mid" : "hologram.trisolaris_eras.phase_late");
                    timeComp = Component.translatable(phaseKey).withStyle(ChatFormatting.GRAY);
                } else {
                    timeComp = Component.literal("??:??").withStyle(ChatFormatting.DARK_GRAY);
                }
            }
        }

        int chaos = Math.round(data.getChaosLevel());
        int alerts = data.getOutpostAlertCount();
        int flops = data.getTotalFlops();

        Component chaosComp;
        if (chaosUnlocked) {
            String trend = data.getLastChaosDelta() > 0.1f ? " ↑" : (data.getLastChaosDelta() < -0.1f ? " ↓" : "");
            chaosComp = Component.literal(chaos + "%" + trend)
                    .withStyle(chaos >= 70 ? ChatFormatting.RED : ChatFormatting.GOLD);
        } else {
            chaosComp = Component.translatable("hologram.trisolaris_eras.chaos_locked")
                    .withStyle(ChatFormatting.DARK_GRAY);
        }

        MutableComponent board = Component.translatable("hologram.trisolaris_eras.header")
                .append(Component.literal("\n"))
                .append(Component.translatable("hologram.trisolaris_eras.current", eraName, timeComp))
                .append(Component.literal("\n"))
                .append(Component.translatable("hologram.trisolaris_eras.next", nextName))
                .append(Component.literal("\n"))
                .append(Component.translatable("hologram.trisolaris_eras.stats", chaosComp, flops))
                .append(Component.literal("\n"))
                .append(alerts > 0
                        ? Component.translatable("hologram.trisolaris_eras.alerts", alerts).withStyle(ChatFormatting.RED)
                        : Component.translatable("hologram.trisolaris_eras.nominal"));

        if (data.isSingleStarMode()) {
            board.append(Component.literal("\n"))
                    .append(Component.translatable("hologram.trisolaris_eras.single_star"));
        } else if (data.isGreatRipActive()) {
            board.append(Component.literal("\n"))
                    .append(Component.translatable("hologram.trisolaris_eras.great_rip"));
        }

        display.setText(board);
    }

    private boolean matchesThisMonolith(Display.TextDisplay td) {
        if (td.getPersistentData().contains(OWNER_POS_KEY)) {
            return td.getPersistentData().getLong(OWNER_POS_KEY) == worldPosition.asLong();
        }
        // Backwards-compatible match for displays placed before OWNER_POS_KEY existed
        double dx = td.getX() - (worldPosition.getX() + 0.5);
        double dy = td.getY() - (worldPosition.getY() + 1.85);
        double dz = td.getZ() - (worldPosition.getZ() + 0.5);
        return dx * dx + dy * dy + dz * dz <= 0.36;
    }

    private AABB displaySearchBox() {
        return new AABB(
                worldPosition.getX() - 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() - 0.5,
                worldPosition.getX() + 1.5, worldPosition.getY() + 3.2, worldPosition.getZ() + 1.5
        );
    }

    @Nullable
    private Display.TextDisplay getOrCreateDisplay(ServerLevel level) {
        Display.TextDisplay primary = null;
        if (displayUuid != null) {
            Entity existing = level.getEntity(displayUuid);
            if (existing instanceof Display.TextDisplay td && td.isAlive()) {
                primary = td;
            }
        }

        // Deduplicate any nearby TextDisplays belonging to this monolith (prevents duplicates on async entity chunk reload)
        List<Display.TextDisplay> nearby = level.getEntitiesOfClass(
                Display.TextDisplay.class,
                displaySearchBox(),
                td -> td.isAlive() && (td.getTags().contains(MONOLITH_TAG) || matchesThisMonolith(td))
        );
        for (Display.TextDisplay td : nearby) {
            if (!matchesThisMonolith(td)) continue;
            if (primary == null) {
                primary = td;
            } else if (!td.getUUID().equals(primary.getUUID())) {
                td.discard();
            }
        }

        if (primary != null) {
            if (!primary.getTags().contains(MONOLITH_TAG)) {
                primary.addTag(MONOLITH_TAG);
            }
            primary.getPersistentData().putLong(OWNER_POS_KEY, worldPosition.asLong());
            if (!primary.getUUID().equals(this.displayUuid)) {
                this.displayUuid = primary.getUUID();
                setChanged();
            }
            return primary;
        }

        Display.TextDisplay td = EntityType.TEXT_DISPLAY.create(level);
        if (td == null) return null;
        td.moveTo(worldPosition.getX() + 0.5, worldPosition.getY() + 1.85, worldPosition.getZ() + 0.5, 0.0f, 0.0f);
        td.setNoGravity(true);
        td.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        td.setLineWidth(240);
        td.setBackgroundColor(0xAA10151E);
        td.setFlags(Display.TextDisplay.FLAG_SHADOW);
        td.setBrightnessOverride(Brightness.FULL_BRIGHT);
        td.setViewRange(1.6f);
        td.addTag(MONOLITH_TAG);
        td.getPersistentData().putLong(OWNER_POS_KEY, worldPosition.asLong());
        td.setTransformation(new Transformation(
                new Vector3f(0.0f, 0.0f, 0.0f),
                new Quaternionf(),
                new Vector3f(0.95f, 0.95f, 0.95f),
                new Quaternionf()
        ));
        level.addFreshEntity(td);
        this.displayUuid = td.getUUID();
        setChanged();
        return td;
    }

    public void cleanupDisplay() {
        if (level instanceof ServerLevel sl) {
            if (displayUuid != null) {
                Entity existing = sl.getEntity(displayUuid);
                if (existing != null) existing.discard();
                displayUuid = null;
            }
            for (Display.TextDisplay td : sl.getEntitiesOfClass(Display.TextDisplay.class, displaySearchBox(), this::matchesThisMonolith)) {
                td.discard();
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (displayUuid != null) {
            tag.putUUID("displayUuid", displayUuid);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID("displayUuid")) {
            displayUuid = tag.getUUID("displayUuid");
        }
    }
}
