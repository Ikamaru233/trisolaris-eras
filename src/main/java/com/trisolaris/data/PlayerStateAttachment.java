package com.trisolaris.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.config.ServerConfig;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public final class PlayerStateAttachment {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, TrisolarisErasMod.MODID);

    public static final Supplier<AttachmentType<PlayerStateData>> PLAYER_STATE = ATTACHMENT_TYPES.register(
            "player_state",
            () -> AttachmentType.builder(() -> PlayerStateData.DEFAULT)
                    .serialize(PlayerStateData.CODEC)
                    .copyOnDeath()
                    .build()
    );

    private PlayerStateAttachment() {
    }

    public static PlayerStateData get(ServerPlayer player) {
        return player.getData(PLAYER_STATE);
    }

    public static void set(ServerPlayer player, PlayerStateData state) {
        player.setData(PLAYER_STATE, state);
    }

    public record PlayerStateData(
            float hypothermia,
            float heatstroke,
            float staticCharge,
            int respawnGraceTicks,
            boolean dehydrated,
            int dehydrateCooldownEras,
            Optional<UUID> markerEntityUuid,
            boolean hasAnchor,
            String anchorDimension,
            double anchorX,
            double anchorY,
            double anchorZ,
            int sneakWakeTicks,
            boolean aegisNightVision
    ) {
        public static final PlayerStateData DEFAULT = new PlayerStateData(
                0.0f, 0.0f, 0.0f, 0,
                false, 0, Optional.empty(), false, "", 0.0, 0.0, 0.0, 0, true
        );

        public static final Codec<PlayerStateData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.optionalFieldOf("hypothermia", 0.0f).forGetter(PlayerStateData::hypothermia),
                Codec.FLOAT.optionalFieldOf("heatstroke", 0.0f).forGetter(PlayerStateData::heatstroke),
                Codec.FLOAT.optionalFieldOf("static_charge", 0.0f).forGetter(PlayerStateData::staticCharge),
                Codec.INT.optionalFieldOf("respawn_grace_ticks", 0).forGetter(PlayerStateData::respawnGraceTicks),
                Codec.BOOL.optionalFieldOf("dehydrated", false).forGetter(PlayerStateData::dehydrated),
                Codec.INT.optionalFieldOf("dehydrate_cooldown_eras", 0).forGetter(PlayerStateData::dehydrateCooldownEras),
                UUIDUtil.CODEC.optionalFieldOf("marker_entity_uuid").forGetter(PlayerStateData::markerEntityUuid),
                Codec.BOOL.optionalFieldOf("has_anchor", false).forGetter(PlayerStateData::hasAnchor),
                Codec.STRING.optionalFieldOf("anchor_dimension", "").forGetter(PlayerStateData::anchorDimension),
                Codec.DOUBLE.optionalFieldOf("anchor_x", 0.0).forGetter(PlayerStateData::anchorX),
                Codec.DOUBLE.optionalFieldOf("anchor_y", 0.0).forGetter(PlayerStateData::anchorY),
                Codec.DOUBLE.optionalFieldOf("anchor_z", 0.0).forGetter(PlayerStateData::anchorZ),
                Codec.INT.optionalFieldOf("sneak_wake_ticks", 0).forGetter(PlayerStateData::sneakWakeTicks),
                Codec.BOOL.optionalFieldOf("aegis_night_vision", true).forGetter(PlayerStateData::aegisNightVision)
        ).apply(instance, PlayerStateData::new));

        public boolean hasRespawnGrace() {
            return respawnGraceTicks > 0;
        }

        public PlayerStateData withHypothermia(float value) {
            return new PlayerStateData(Mth.clamp(value, 0.0f, 100.0f), heatstroke, staticCharge, respawnGraceTicks,
                    dehydrated, dehydrateCooldownEras, markerEntityUuid, hasAnchor, anchorDimension, anchorX, anchorY, anchorZ, sneakWakeTicks, aegisNightVision);
        }

        public PlayerStateData withHeatstroke(float value) {
            return new PlayerStateData(hypothermia, Mth.clamp(value, 0.0f, 100.0f), staticCharge, respawnGraceTicks,
                    dehydrated, dehydrateCooldownEras, markerEntityUuid, hasAnchor, anchorDimension, anchorX, anchorY, anchorZ, sneakWakeTicks, aegisNightVision);
        }

        public PlayerStateData withStaticCharge(float value) {
            return new PlayerStateData(hypothermia, heatstroke, Mth.clamp(value, 0.0f, 100.0f), respawnGraceTicks,
                    dehydrated, dehydrateCooldownEras, markerEntityUuid, hasAnchor, anchorDimension, anchorX, anchorY, anchorZ, sneakWakeTicks, aegisNightVision);
        }

        public PlayerStateData withRespawnGraceTicks(int ticks) {
            return new PlayerStateData(hypothermia, heatstroke, staticCharge, Math.max(0, ticks),
                    dehydrated, dehydrateCooldownEras, markerEntityUuid, hasAnchor, anchorDimension, anchorX, anchorY, anchorZ, sneakWakeTicks, aegisNightVision);
        }

        public PlayerStateData withDehydrated(UUID markerUuid, String dimId, double x, double y, double z) {
            return new PlayerStateData(hypothermia, heatstroke, staticCharge, respawnGraceTicks,
                    true, dehydrateCooldownEras, Optional.of(markerUuid), true, dimId, x, y, z, 0, aegisNightVision);
        }

        public PlayerStateData withRehydrated(int newCooldownEras) {
            return new PlayerStateData(hypothermia, heatstroke, staticCharge, respawnGraceTicks,
                    false, Math.max(0, newCooldownEras), Optional.empty(), false, "", 0.0, 0.0, 0.0, 0, aegisNightVision);
        }

        public PlayerStateData withCooldownEras(int cooldownEras) {
            return new PlayerStateData(hypothermia, heatstroke, staticCharge, respawnGraceTicks,
                    dehydrated, Math.max(0, cooldownEras), markerEntityUuid, hasAnchor, anchorDimension, anchorX, anchorY, anchorZ, sneakWakeTicks, aegisNightVision);
        }

        public PlayerStateData withSneakWakeTicks(int ticks) {
            return new PlayerStateData(hypothermia, heatstroke, staticCharge, respawnGraceTicks,
                    dehydrated, dehydrateCooldownEras, markerEntityUuid, hasAnchor, anchorDimension, anchorX, anchorY, anchorZ, Math.max(0, ticks), aegisNightVision);
        }

        public PlayerStateData withAegisNightVision(boolean enabled) {
            return new PlayerStateData(hypothermia, heatstroke, staticCharge, respawnGraceTicks,
                    dehydrated, dehydrateCooldownEras, markerEntityUuid, hasAnchor, anchorDimension, anchorX, anchorY, anchorZ, sneakWakeTicks, enabled);
        }

        public PlayerStateData resetOnRespawn() {
            return new PlayerStateData(
                    0.0f, 0.0f, 0.0f,
                    ServerConfig.getRespawnGraceTicks(),
                    false, this.dehydrateCooldownEras,
                    Optional.empty(), false, "", 0.0, 0.0, 0.0, 0,
                    this.aegisNightVision
            );
        }
    }
}
