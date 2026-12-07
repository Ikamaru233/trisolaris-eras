package com.trisolaris.network;

import com.trisolaris.TrisolarisErasMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S payload for toggling machine settings (AutoMaintainer enabled, ThermalCompressor heat/cool mode, ShelterCore boundary preview).
 */
public record MachineTogglePayload(BlockPos pos, int toggleType) implements CustomPacketPayload {
    public static final int TOGGLE_MAINTAINER_ENABLED = 0;
    public static final int TOGGLE_THERMAL_MODE = 1;
    public static final int TOGGLE_SHELTER_PREVIEW = 2;

    public static final CustomPacketPayload.Type<MachineTogglePayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "machine_toggle"));

    public static final StreamCodec<FriendlyByteBuf, MachineTogglePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MachineTogglePayload decode(FriendlyByteBuf buf) {
            return new MachineTogglePayload(buf.readBlockPos(), buf.readVarInt());
        }

        @Override
        public void encode(FriendlyByteBuf buf, MachineTogglePayload p) {
            buf.writeBlockPos(p.pos);
            buf.writeVarInt(p.toggleType);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
