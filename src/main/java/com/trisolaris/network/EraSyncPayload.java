package com.trisolaris.network;

import com.trisolaris.TrisolarisErasMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record EraSyncPayload(
        ResourceLocation currentEraId,
        ResourceLocation nextEraId,
        int remainingTicks,
        int totalEraTicks,
        float chaosLevel,
        boolean fastForwardActive,
        boolean singleStarMode,
        boolean singleStarTempOverride,
        boolean chaosLockBroken,
        boolean greatRipActive,
        boolean forecastDecoded,
        boolean soloProtected,
        boolean chaosTelemetryUnlocked,
        float lastChaosDelta,
        int outpostAlertCount,
        int totalFlops,
        int astralDecodeProgress,
        int calendarPrecision,
        int nextDurationClass
) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<EraSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "era_sync"));

    public static final StreamCodec<FriendlyByteBuf, EraSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public EraSyncPayload decode(FriendlyByteBuf buf) {
            ResourceLocation current = buf.readResourceLocation();
            ResourceLocation next = buf.readResourceLocation();
            int remaining = buf.readVarInt();
            int total = buf.readVarInt();
            float chaos = buf.readFloat();
            int flags = buf.readVarInt();
            float lastDelta = buf.readFloat();
            int alerts = buf.readVarInt();
            int flops = buf.readVarInt();
            int decode = buf.readVarInt();
            int precision = buf.readVarInt();
            int nextDurClass = buf.readVarInt();
            return new EraSyncPayload(
                    current, next, remaining, total, chaos,
                    (flags & 1) != 0,
                    (flags & 2) != 0,
                    (flags & 128) != 0,
                    (flags & 4) != 0,
                    (flags & 8) != 0,
                    (flags & 16) != 0,
                    (flags & 32) != 0,
                    (flags & 64) != 0,
                    lastDelta,
                    alerts, flops, decode, precision, nextDurClass
            );
        }

        @Override
        public void encode(FriendlyByteBuf buf, EraSyncPayload p) {
            buf.writeResourceLocation(p.currentEraId);
            buf.writeResourceLocation(p.nextEraId);
            buf.writeVarInt(p.remainingTicks);
            buf.writeVarInt(p.totalEraTicks);
            buf.writeFloat(p.chaosLevel);
            int flags = (p.fastForwardActive ? 1 : 0)
                    | (p.singleStarMode ? 2 : 0)
                    | (p.chaosLockBroken ? 4 : 0)
                    | (p.greatRipActive ? 8 : 0)
                    | (p.forecastDecoded ? 16 : 0)
                    | (p.soloProtected ? 32 : 0)
                    | (p.chaosTelemetryUnlocked ? 64 : 0)
                    | (p.singleStarTempOverride ? 128 : 0);
            buf.writeVarInt(flags);
            buf.writeFloat(p.lastChaosDelta);
            buf.writeVarInt(p.outpostAlertCount);
            buf.writeVarInt(p.totalFlops);
            buf.writeVarInt(p.astralDecodeProgress);
            buf.writeVarInt(p.calendarPrecision);
            buf.writeVarInt(p.nextDurationClass);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
