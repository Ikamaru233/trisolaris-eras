package com.trisolaris.era;

import com.trisolaris.TrisolarisErasMod;
import com.trisolaris.api.Era;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.data.EraSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Eclipse Miasma Era: perpetual solar eclipse darkness.
 * Surface (Y > 40) is shrouded in toxic miasma unless wearing Filtration Mask or inside Shelter Core;
 * deep caverns (Y < 0) are completely clear and safe.
 */
public final class EclipseEra implements Era {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(TrisolarisErasMod.MODID, "eclipse");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("era.trisolaris_eras.eclipse");
    }

    @Override
    public int getDefaultDurationTicks() {
        return ServerConfig.getEclipseEraDurationTicks();
    }

    @Override
    public void onStart(ServerLevel level, EraSavedData data) {
    }

    @Override
    public void onWorldTick(ServerLevel level, EraSavedData data) {
    }

    @Override
    public void onPlayerTick(ServerPlayer player, EraSavedData data) {
        if (player.tickCount % 20 != 0) {
            return;
        }
        if (ShelterHelper.isPlayerExempt(player, data)) {
            return;
        }

        // Deep underground (Y < 0) is completely clear; only Y > 40 suffers surface miasma
        if (player.blockPosition().getY() <= 40) {
            return;
        }
        if (ShelterHelper.wearsFiltrationMask(player)) {
            return;
        }

        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 65, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 45, 0, true, false, true));
        if (player.tickCount % 80 == 0 && player.level().canSeeSky(player.blockPosition())) {
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0, true, true, true));
        }
    }

    @Override
    public void onEnd(ServerLevel level, EraSavedData data) {
    }
}
