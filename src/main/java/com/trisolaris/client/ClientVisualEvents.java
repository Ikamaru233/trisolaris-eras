package com.trisolaris.client;

import com.trisolaris.config.ClientConfig;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.era.CryoEra;
import com.trisolaris.era.EclipseEra;
import com.trisolaris.era.EmpEra;
import com.trisolaris.era.ScorchEra;
import com.trisolaris.era.ShelterHelper;
import com.trisolaris.era.ZeroGEra;
import com.trisolaris.network.ToggleAegisNightVisionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client-side atmospheric fog shifts for all 6 Eras + Great Rip, camera seismic shake, and ambient era particles.
 */
public final class ClientVisualEvents {
    private ClientVisualEvents() {
    }

    private static boolean isAffectedClientDimension(ClientLevel level) {
        return ServerConfig.isAffectedDimension(level.dimension().location());
    }

    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !isAffectedClientDimension(level)) {
            return;
        }

        if (ClientEraState.isGreatRipActive()) {
            event.setRed(Mth.lerp(0.65f, event.getRed(), 0.72f));
            event.setGreen(Mth.lerp(0.65f, event.getGreen(), 0.18f));
            event.setBlue(Mth.lerp(0.65f, event.getBlue(), 0.14f));
            return;
        }

        double cameraY = event.getCamera().getPosition().y;
        float omen = ClientEraState.getOmenBlendFactor();
        FogTarget current = fogTargetFor(ClientEraState.getCurrentEraId(), cameraY);
        FogTarget next = fogTargetFor(ClientEraState.getNextEraId(), cameraY);

        float blend = Mth.lerp(omen, current.blend, next.blend);
        if (blend <= 0.005f) {
            return;
        }

        float targetR = Mth.lerp(omen, current.r, next.r);
        float targetG = Mth.lerp(omen, current.g, next.g);
        float targetB = Mth.lerp(omen, current.b, next.b);

        event.setRed(Mth.lerp(blend, event.getRed(), targetR));
        event.setGreen(Mth.lerp(blend, event.getGreen(), targetG));
        event.setBlue(Mth.lerp(blend, event.getBlue(), targetB));
    }

    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!ClientConfig.isScreenShakeEnabled() || !ClientEraState.isGreatRipActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused() || !isAffectedClientDimension(mc.level)) {
            return;
        }
        double time = mc.level.getGameTime() + event.getPartialTick();
        float intensity = 0.85f;
        float shakePitch = (float) (Math.sin(time * 2.1) * intensity * 0.7);
        float shakeYaw = (float) (Math.cos(time * 1.7) * intensity * 0.7);
        float shakeRoll = (float) (Math.sin(time * 2.9) * intensity * 1.1);
        event.setPitch(event.getPitch() + shakePitch);
        event.setYaw(event.getYaw() + shakeYaw);
        event.setRoll(event.getRoll() + shakeRoll);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null || mc.isPaused()) {
            return;
        }

        // Handle Aegis Suit Night Vision toggle across ALL dimensions (Overworld, Nether, End, modded)
        boolean togglePressed = false;
        while (TrisolarisErasClient.TOGGLE_AEGIS_NIGHT_VISION.consumeClick()) {
            togglePressed = true;
        }
        if (togglePressed && mc.screen == null && ShelterHelper.hasFullAegisSet(player)) {
            PacketDistributor.sendToServer(ToggleAegisNightVisionPayload.INSTANCE);
        }

        if (!isAffectedClientDimension(level)) {
            return;
        }

        ResourceLocation eraId = ClientEraState.getCurrentEraId();
        RandomSource random = level.random;

        if (ClientEraState.isGreatRipActive()) {
            for (int i = 0; i < 3; i++) {
                double px = player.getX() + (random.nextDouble() - 0.5) * 20.0;
                double py = player.getY() + random.nextDouble() * 5.0;
                double pz = player.getZ() + (random.nextDouble() - 0.5) * 20.0;
                level.addParticle(ParticleTypes.ASH, px, py, pz, 0.0, 0.12 + random.nextDouble() * 0.1, 0.0);
            }
        }

        if (CryoEra.ID.equals(eraId)) {
            for (int i = 0; i < 2; i++) {
                double px = player.getX() + (random.nextDouble() - 0.5) * 18.0;
                double py = player.getY() + 1.5 + random.nextDouble() * 8.0;
                double pz = player.getZ() + (random.nextDouble() - 0.5) * 18.0;
                level.addParticle(ParticleTypes.SNOWFLAKE, px, py, pz,
                        (random.nextDouble() - 0.5) * 0.03, -0.04 - random.nextDouble() * 0.03, (random.nextDouble() - 0.5) * 0.03);
            }
        } else if (ScorchEra.ID.equals(eraId)) {
            if (level.getGameTime() % 2 == 0) {
                double px = player.getX() + (random.nextDouble() - 0.5) * 16.0;
                double py = player.getY() + random.nextDouble() * 6.0;
                double pz = player.getZ() + (random.nextDouble() - 0.5) * 16.0;
                level.addParticle(ParticleTypes.WHITE_ASH, px, py, pz, 0.02, 0.01, 0.0);
            }
        } else if (ZeroGEra.ID.equals(eraId)) {
            if (level.getGameTime() % 2 == 0) {
                double px = player.getX() + (random.nextDouble() - 0.5) * 18.0;
                double py = player.getY() - 1.0 + random.nextDouble() * 8.0;
                double pz = player.getZ() + (random.nextDouble() - 0.5) * 18.0;
                level.addParticle(ParticleTypes.END_ROD, px, py, pz,
                        (random.nextDouble() - 0.5) * 0.015, 0.025 + random.nextDouble() * 0.03, (random.nextDouble() - 0.5) * 0.015);
            }
        } else if (EclipseEra.ID.equals(eraId) && player.blockPosition().getY() > 40) {
            if (level.getGameTime() % 2 == 0) {
                double px = player.getX() + (random.nextDouble() - 0.5) * 16.0;
                double py = player.getY() + random.nextDouble() * 4.0;
                double pz = player.getZ() + (random.nextDouble() - 0.5) * 16.0;
                level.addParticle(ParticleTypes.WARPED_SPORE, px, py, pz, 0.0, 0.01, 0.0);
            }
        } else if (EmpEra.ID.equals(eraId)) {
            if (level.getGameTime() % 3 == 0) {
                double px = player.getX() + (random.nextDouble() - 0.5) * 16.0;
                double py = player.getY() + 1.0 + random.nextDouble() * 6.0;
                double pz = player.getZ() + (random.nextDouble() - 0.5) * 16.0;
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, px, py, pz,
                        (random.nextDouble() - 0.5) * 0.05, 0.02, (random.nextDouble() - 0.5) * 0.05);
            }
        }
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientEraState.reset();
        ClientResearchState.reset();
        ClientZoneState.reset();
    }

    private record FogTarget(float r, float g, float b, float blend) {
    }

    private static FogTarget fogTargetFor(ResourceLocation eraId, double cameraY) {
        if (CryoEra.ID.equals(eraId)) return new FogTarget(0.56f, 0.70f, 0.84f, 0.54f);
        if (ScorchEra.ID.equals(eraId)) return new FogTarget(0.95f, 0.54f, 0.26f, 0.42f);
        if (ZeroGEra.ID.equals(eraId)) return new FogTarget(0.90f, 0.75f, 0.58f, 0.22f);
        if (EclipseEra.ID.equals(eraId)) {
            // Deep caves (Y <= 0) are completely clear during Eclipse; miasma fog smoothly intensifies up to Y >= 40
            float depthFade = Mth.clamp((float) (cameraY / 40.0), 0.0f, 1.0f);
            return new FogTarget(0.10f, 0.08f, 0.16f, 0.78f * depthFade);
        }
        if (EmpEra.ID.equals(eraId)) return new FogTarget(0.28f, 0.34f, 0.52f, 0.48f);
        return new FogTarget(0.75f, 0.82f, 0.90f, 0.0f);
    }
}
