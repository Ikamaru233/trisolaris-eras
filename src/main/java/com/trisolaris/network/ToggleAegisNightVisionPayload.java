package com.trisolaris.network;

import com.trisolaris.TrisolarisErasMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * C2S packet sent when a player wearing the full 4-piece Aegis Suit presses the Night Vision toggle keybind.
 */
public enum ToggleAegisNightVisionPayload implements CustomPacketPayload {
    INSTANCE;

    public static final CustomPacketPayload.Type<ToggleAegisNightVisionPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(
                    TrisolarisErasMod.MODID, "toggle_aegis_night_vision"));

    public static final StreamCodec<ByteBuf, ToggleAegisNightVisionPayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
