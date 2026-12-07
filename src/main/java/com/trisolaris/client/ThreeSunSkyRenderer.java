package com.trisolaris.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.trisolaris.config.ClientConfig;
import com.trisolaris.config.ServerConfig;
import com.trisolaris.era.CryoEra;
import com.trisolaris.era.EclipseEra;
import com.trisolaris.era.EmpEra;
import com.trisolaris.era.ScorchEra;
import com.trisolaris.era.ZeroGEra;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Custom Three-Sun sky renderer supporting all 6 Eras, 10% omen interpolation,
 * Single-Star permanent equilibrium (1 sun), Eclipse black-disc golden corona,
 * and Great Rip looming crimson giant sun.
 * Strictly uses Minecraft 1.21.1 BufferBuilder.addVertex + BufferUploader.drawWithShader.
 */
public class ThreeSunSkyRenderer extends DimensionSpecialEffects.OverworldEffects {
    private static final ResourceLocation SUN_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/environment/sun.png");
    private static final ResourceLocation MOON_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png");

    private static final float[][] STAR_POSITIONS = generateStarPositions(360);
    private final OmenAngleTracker omenAngleTracker = new OmenAngleTracker();

    private record SunSpec(
            float orbitSpeedMul,
            float orbitOffsetDeg,
            float tiltDeg,
            float yawDeg,
            float size,
            float r,
            float g,
            float b,
            float alpha
    ) {
        static SunSpec lerp(SunSpec a, SunSpec b, float t) {
            return new SunSpec(
                    Mth.lerp(t, a.orbitSpeedMul, b.orbitSpeedMul),
                    Mth.lerp(t, a.orbitOffsetDeg, b.orbitOffsetDeg),
                    Mth.lerp(t, a.tiltDeg, b.tiltDeg),
                    Mth.lerp(t, a.yawDeg, b.yawDeg),
                    Mth.lerp(t, a.size, b.size),
                    Mth.lerp(t, a.r, b.r),
                    Mth.lerp(t, a.g, b.g),
                    Mth.lerp(t, a.b, b.b),
                    Mth.lerp(t, a.alpha, b.alpha)
            );
        }
    }

    private record EraSkyProfile(
            SunSpec sun1,
            SunSpec sun2,
            SunSpec sun3,
            float skyTintR,
            float skyTintG,
            float skyTintB,
            float skyTintWeight,
            float minStarVisibility,
            boolean eclipseCore
    ) {
    }

    private static final EraSkyProfile SINGLE_STAR_PROFILE = new EraSkyProfile(
            new SunSpec(1.0f, 0.0f, 0.0f, -90.0f, 30.0f, 1.0f, 0.97f, 0.88f, 1.0f),
            new SunSpec(1.0f, 120.0f, 20.0f, -60.0f, 0.0f, 1.0f, 1.0f, 1.0f, 0.0f),
            new SunSpec(1.0f, 240.0f, -20.0f, -120.0f, 0.0f, 1.0f, 1.0f, 1.0f, 0.0f),
            1.0f, 1.0f, 1.0f, 0.0f, 0.0f, false
    );

    private static final EraSkyProfile STABLE_PROFILE = new EraSkyProfile(
            new SunSpec(1.0f, 0.0f, 0.0f, -90.0f, 30.0f, 1.0f, 0.96f, 0.85f, 1.0f),
            new SunSpec(1.35f, 112.0f, 36.0f, -52.0f, 4.5f, 1.0f, 0.90f, 0.74f, 0.78f),
            new SunSpec(0.72f, 238.0f, -42.0f, -128.0f, 3.6f, 0.86f, 0.93f, 1.0f, 0.72f),
            1.0f, 1.0f, 1.0f, 0.0f, 0.0f, false
    );

    private static final EraSkyProfile CRYO_PROFILE = new EraSkyProfile(
            new SunSpec(0.65f, 22.0f, 16.0f, -80.0f, 5.5f, 0.65f, 0.86f, 1.0f, 0.92f),
            new SunSpec(0.85f, 148.0f, 42.0f, -35.0f, 4.4f, 0.60f, 0.82f, 1.0f, 0.85f),
            new SunSpec(0.50f, 265.0f, -38.0f, -140.0f, 3.8f, 0.72f, 0.90f, 1.0f, 0.82f),
            0.46f, 0.58f, 0.72f, 0.58f, 0.35f, false
    );

    private static final EraSkyProfile SCORCH_PROFILE = new EraSkyProfile(
            // Three blazing suns clustered close overhead!
            new SunSpec(1.0f, 0.0f, 6.0f, -90.0f, 56.0f, 1.0f, 0.74f, 0.28f, 1.0f),
            new SunSpec(1.0f, -18.0f, 22.0f, -72.0f, 42.0f, 1.0f, 0.52f, 0.16f, 0.96f),
            new SunSpec(1.0f, 20.0f, -20.0f, -108.0f, 38.0f, 1.0f, 0.88f, 0.45f, 0.96f),
            0.96f, 0.48f, 0.18f, 0.52f, 0.0f, false
    );

    private static final EraSkyProfile ZERO_G_PROFILE = new EraSkyProfile(
            new SunSpec(0.22f, 70.0f, 8.0f, -90.0f, 135.0f, 1.0f, 0.62f, 0.22f, 1.0f),
            new SunSpec(1.15f, 42.0f, 28.0f, -64.0f, 11.5f, 1.0f, 0.84f, 0.52f, 0.92f),
            new SunSpec(0.90f, 118.0f, -26.0f, -118.0f, 8.5f, 1.0f, 0.76f, 0.44f, 0.88f),
            0.88f, 0.62f, 0.40f, 0.34f, 0.15f, false
    );

    private static final EraSkyProfile ECLIPSE_PROFILE = new EraSkyProfile(
            // Giant eclipsed sun with fiery amber corona + dark occluded sky
            new SunSpec(0.15f, 45.0f, 10.0f, -90.0f, 62.0f, 1.0f, 0.45f, 0.15f, 0.92f),
            new SunSpec(0.80f, 170.0f, 35.0f, -45.0f, 5.0f, 0.72f, 0.50f, 0.95f, 0.65f),
            new SunSpec(0.60f, 280.0f, -35.0f, -135.0f, 4.5f, 0.55f, 0.40f, 0.88f, 0.60f),
            0.09f, 0.07f, 0.14f, 0.85f, 0.82f, true
    );

    private static final EraSkyProfile EMP_PROFILE = new EraSkyProfile(
            new SunSpec(1.4f, 15.0f, 25.0f, -85.0f, 22.0f, 0.68f, 0.86f, 1.0f, 0.95f),
            new SunSpec(1.8f, 135.0f, -30.0f, -40.0f, 16.0f, 0.82f, 0.64f, 1.0f, 0.90f),
            new SunSpec(1.2f, 250.0f, 44.0f, -130.0f, 14.0f, 0.56f, 0.94f, 1.0f, 0.88f),
            0.22f, 0.28f, 0.44f, 0.62f, 0.40f, false
    );

    private static final EraSkyProfile GREAT_RIP_PROFILE = new EraSkyProfile(
            // Colossal Roche-limit crimson sun looming over the whole sky
            new SunSpec(0.05f, 52.0f, 4.0f, -90.0f, 220.0f, 1.0f, 0.24f, 0.10f, 1.0f),
            new SunSpec(1.6f, 20.0f, 32.0f, -55.0f, 24.0f, 1.0f, 0.55f, 0.18f, 0.95f),
            new SunSpec(1.3f, 95.0f, -28.0f, -125.0f, 18.0f, 1.0f, 0.70f, 0.25f, 0.92f),
            0.65f, 0.14f, 0.10f, 0.72f, 0.25f, false
    );

    @Override
    public boolean renderSky(
            ClientLevel level,
            int ticks,
            float partialTick,
            Matrix4f modelViewMatrix,
            Camera camera,
            Matrix4f projectionMatrix,
            boolean isFoggy,
            Runnable setupFog
    ) {
        if (!ClientConfig.isCustomSkyRendererEnabled()
                || !ServerConfig.isAffectedDimension(level.dimension().location())) {
            return false;
        }

        setupFog.run();
        if (isFoggy) {
            return true;
        }

        FogType fogType = camera.getFluidInCamera();
        if (fogType == FogType.POWDER_SNOW || fogType == FogType.LAVA) {
            return true;
        }

        boolean singleStar = ClientEraState.isSingleStarMode() && !ClientEraState.isSingleStarTempOverride();
        boolean greatRip = ClientEraState.isGreatRipActive();
        float omen = (singleStar || greatRip) ? 0.0f : ClientEraState.getOmenBlendFactor();

        EraSkyProfile current = greatRip ? GREAT_RIP_PROFILE
                : (singleStar ? SINGLE_STAR_PROFILE : profileFor(ClientEraState.getCurrentEraId()));
        EraSkyProfile next = (singleStar || greatRip) ? current
                : (ClientEraState.isSingleStarMode() ? SINGLE_STAR_PROFILE : profileFor(ClientEraState.getNextEraId()));

        float tintR = Mth.lerp(omen, current.skyTintR, next.skyTintR);
        float tintG = Mth.lerp(omen, current.skyTintG, next.skyTintG);
        float tintB = Mth.lerp(omen, current.skyTintB, next.skyTintB);
        float tintW = Mth.lerp(omen, current.skyTintWeight, next.skyTintWeight);
        float minStars = Mth.lerp(omen, current.minStarVisibility, next.minStarVisibility);

        Vec3 baseSky = level.getSkyColor(camera.getPosition(), partialTick);
        float skyR = Mth.lerp(tintW, (float) baseSky.x, tintR);
        float skyG = Mth.lerp(tintW, (float) baseSky.y, tintG);
        float skyB = Mth.lerp(tintW, (float) baseSky.z, tintB);

        PoseStack poseStack = new PoseStack();
        poseStack.mulPose(modelViewMatrix);

        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        FogRenderer.levelFogColor();

        renderSkyDome(poseStack, skyR, skyG, skyB);

        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO
        );

        float rainFade = 1.0f - level.getRainLevel(partialTick);
        float timeOfDay = level.getTimeOfDay(partialTick);
        float dayAngle = timeOfDay * 360.0f;

        // Continuous unbounded day count prevents non-integer-speed suns from snapping at midnight;
        // during perpetual-noon Scorch lock, anchor smoothly at exact zenith so client 20-tick time sync never twitches.
        long rawDayTime = level.getDayTime();
        long timeInDay = Math.floorMod(rawDayTime, 24000L);
        boolean scorchNoonHold = ScorchEra.ID.equals(ClientEraState.getCurrentEraId())
                && !ClientEraState.isFastForwardActive()
                && !singleStar && !greatRip
                && timeInDay >= 5920L && timeInDay <= 6080L;
        double smoothTick = (!scorchNoonHold && level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) ? (double) partialTick : 0.0;
        double continuousDays = scorchNoonHold
                ? Math.floor(rawDayTime / 24000.0)
                : ((rawDayTime + smoothTick) / 24000.0 - 0.25);

        float starAlpha = Math.max(level.getStarBrightness(partialTick), minStars) * rainFade;
        if (starAlpha > 0.01f) {
            renderStars(poseStack, dayAngle, starAlpha);
        }

        renderMoon(poseStack, level, dayAngle, rainFade);

        SunSpec sun1 = SunSpec.lerp(current.sun1, next.sun1, omen);
        SunSpec sun2 = SunSpec.lerp(current.sun2, next.sun2, omen);
        SunSpec sun3 = SunSpec.lerp(current.sun3, next.sun3, omen);

        ResourceLocation curId = ClientEraState.getCurrentEraId();
        ResourceLocation nxtId = (singleStar || greatRip) ? curId : ClientEraState.getNextEraId();
        omenAngleTracker.syncOmenState(curId, nxtId, omen, continuousDays,
                current.sun1, current.sun2, current.sun3,
                next.sun1, next.sun2, next.sun3);

        float sun1Angle = omenAngleTracker.blend(0, continuousDays, current.sun1, next.sun1, omen);
        float sun2Angle = omenAngleTracker.blend(1, continuousDays, current.sun2, next.sun2, omen);
        float sun3Angle = omenAngleTracker.blend(2, continuousDays, current.sun3, next.sun3, omen);

        renderSun(poseStack, sun1Angle, sun1, rainFade);
        if (!singleStar) {
            renderSun(poseStack, sun2Angle, sun2, rainFade);
            renderSun(poseStack, sun3Angle, sun3, rainFade);
        }

        // Smoothly fade solid black eclipsing core over Sun 1 into/out of Eclipse Era
        float eclipseAlpha = Mth.lerp(omen, current.eclipseCore ? 1.0f : 0.0f, next.eclipseCore ? 1.0f : 0.0f) * rainFade;
        if (eclipseAlpha > 0.01f && !singleStar && !greatRip) {
            RenderSystem.defaultBlendFunc();
            renderEclipseDisc(poseStack, sun1Angle, sun1, eclipseAlpha);
        }

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);

        return true;
    }

    private static EraSkyProfile profileFor(ResourceLocation eraId) {
        if (CryoEra.ID.equals(eraId)) return CRYO_PROFILE;
        if (ScorchEra.ID.equals(eraId)) return SCORCH_PROFILE;
        if (ZeroGEra.ID.equals(eraId)) return ZERO_G_PROFILE;
        if (EclipseEra.ID.equals(eraId)) return ECLIPSE_PROFILE;
        if (EmpEra.ID.equals(eraId)) return EMP_PROFILE;
        return STABLE_PROFILE;
    }

    /**
     * Tracks unwrapped 360-degree revolution offsets per sun during a 10% omen transition so
     * differing orbit speeds never flip across +-180 degrees mid-omen while landing seamlessly on next era.
     */
    static final class OmenAngleTracker {
        private ResourceLocation lastFromId;
        private ResourceLocation lastToId;
        private boolean inOmen = false;
        private final double[] wrapOffsets = new double[3];

        void syncOmenState(ResourceLocation fromId, ResourceLocation toId, float omen, double continuousDays,
                           SunSpec f1, SunSpec f2, SunSpec f3, SunSpec t1, SunSpec t2, SunSpec t3) {
            if (omen <= 0.0001f || fromId.equals(toId)) {
                inOmen = false;
                lastFromId = fromId;
                lastToId = toId;
                return;
            }
            if (!inOmen || !fromId.equals(lastFromId) || !toId.equals(lastToId)) {
                inOmen = true;
                lastFromId = fromId;
                lastToId = toId;
                wrapOffsets[0] = computeWrapOffset(continuousDays, f1, t1);
                wrapOffsets[1] = computeWrapOffset(continuousDays, f2, t2);
                wrapOffsets[2] = computeWrapOffset(continuousDays, f3, t3);
            }
        }

        private static double computeWrapOffset(double continuousDays, SunSpec from, SunSpec to) {
            double rawARev = continuousDays * from.orbitSpeedMul + from.orbitOffsetDeg / 360.0;
            double rawBRev = continuousDays * to.orbitSpeedMul + to.orbitOffsetDeg / 360.0;
            return Math.round(rawARev - rawBRev) * 360.0;
        }

        float blend(int idx, double continuousDays, SunSpec from, SunSpec to, float omen) {
            double rawA = continuousDays * from.orbitSpeedMul * 360.0 + from.orbitOffsetDeg;
            if (omen <= 0.0001f || !inOmen) {
                return normalizeDeg(rawA);
            }
            double rawB = continuousDays * to.orbitSpeedMul * 360.0 + to.orbitOffsetDeg;
            if (omen >= 0.9999f) {
                return normalizeDeg(rawB);
            }
            double targetB = rawB + wrapOffsets[idx];
            return normalizeDeg(rawA + (targetB - rawA) * omen);
        }

        static float normalizeDeg(double deg) {
            double m = deg % 360.0;
            if (m < 0.0) m += 360.0;
            return (float) m;
        }
    }

    private static void renderEclipseDisc(PoseStack poseStack, float sunAngle, SunSpec spec, float alpha) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(spec.yawDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(spec.tiltDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(sunAngle));

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        float s = spec.size * 0.42f;
        float clampedAlpha = Mth.clamp(alpha, 0.0f, 1.0f);
        Matrix4f matrix = poseStack.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        buffer.addVertex(matrix, -s, 99.5f, -s).setColor(0.03f, 0.02f, 0.05f, clampedAlpha);
        buffer.addVertex(matrix, s, 99.5f, -s).setColor(0.03f, 0.02f, 0.05f, clampedAlpha);
        buffer.addVertex(matrix, s, 99.5f, s).setColor(0.03f, 0.02f, 0.05f, clampedAlpha);
        buffer.addVertex(matrix, -s, 99.5f, s).setColor(0.03f, 0.02f, 0.05f, clampedAlpha);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        poseStack.popPose();
    }

    private static void renderSkyDome(PoseStack poseStack, float skyR, float skyG, float skyB) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f matrix = poseStack.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        float zenithR = Mth.clamp(skyR * 0.78f, 0.0f, 1.0f);
        float zenithG = Mth.clamp(skyG * 0.84f, 0.0f, 1.0f);
        float zenithB = Mth.clamp(skyB * 0.96f, 0.0f, 1.0f);

        float horizonR = Mth.clamp(skyR * 1.12f, 0.0f, 1.0f);
        float horizonG = Mth.clamp(skyG * 1.10f, 0.0f, 1.0f);
        float horizonB = Mth.clamp(skyB * 1.08f, 0.0f, 1.0f);

        float nadirR = Mth.clamp(skyR * 0.25f, 0.0f, 1.0f);
        float nadirG = Mth.clamp(skyG * 0.28f, 0.0f, 1.0f);
        float nadirB = Mth.clamp(skyB * 0.34f, 0.0f, 1.0f);

        float radius = 160.0f;
        int segments = 32;
        float[] pitches = {90.0f, 45.0f, 12.0f, -6.0f, -45.0f, -90.0f};
        float[][] colors = {
                {zenithR, zenithG, zenithB},
                {Mth.lerp(0.35f, zenithR, horizonR), Mth.lerp(0.35f, zenithG, horizonG), Mth.lerp(0.35f, zenithB, horizonB)},
                {horizonR, horizonG, horizonB},
                {Mth.lerp(0.55f, horizonR, nadirR), Mth.lerp(0.55f, horizonG, nadirG), Mth.lerp(0.55f, horizonB, nadirB)},
                {nadirR, nadirG, nadirB},
                {nadirR * 0.7f, nadirG * 0.7f, nadirB * 0.7f}
        };

        for (int p = 0; p < pitches.length - 1; p++) {
            float pitch1 = pitches[p] * Mth.DEG_TO_RAD;
            float pitch2 = pitches[p + 1] * Mth.DEG_TO_RAD;
            float y1 = Mth.sin(pitch1) * radius, r1 = Mth.cos(pitch1) * radius;
            float y2 = Mth.sin(pitch2) * radius, r2 = Mth.cos(pitch2) * radius;
            float[] c1 = colors[p], c2 = colors[p + 1];

            for (int s = 0; s < segments; s++) {
                float a1 = (s / (float) segments) * Mth.TWO_PI;
                float a2 = ((s + 1) / (float) segments) * Mth.TWO_PI;
                float cos1 = Mth.cos(a1), sin1 = Mth.sin(a1);
                float cos2 = Mth.cos(a2), sin2 = Mth.sin(a2);

                buffer.addVertex(matrix, cos1 * r1, y1, sin1 * r1).setColor(c1[0], c1[1], c1[2], 1.0f);
                buffer.addVertex(matrix, cos2 * r1, y1, sin2 * r1).setColor(c1[0], c1[1], c1[2], 1.0f);
                buffer.addVertex(matrix, cos2 * r2, y2, sin2 * r2).setColor(c2[0], c2[1], c2[2], 1.0f);
                buffer.addVertex(matrix, cos1 * r2, y2, sin1 * r2).setColor(c2[0], c2[1], c2[2], 1.0f);
            }
        }

        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    private static void renderStars(PoseStack poseStack, float dayAngle, float alpha) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0f));
        poseStack.mulPose(Axis.XP.rotationDegrees(dayAngle));

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f matrix = poseStack.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        for (float[] star : STAR_POSITIONS) {
            float dx = star[0], dy = star[1], dz = star[2], size = star[3];
            float cx = dx * 100.0f, cy = dy * 100.0f, cz = dz * 100.0f;
            float ux = Math.abs(dy) < 0.9f ? -dz : 1.0f;
            float uy = 0.0f;
            float uz = Math.abs(dy) < 0.9f ? dx : 0.0f;
            float uLen = Mth.sqrt(ux * ux + uy * uy + uz * uz);
            ux /= uLen; uz /= uLen;
            float vx = dy * uz - dz * uy, vy = dz * ux - dx * uz, vz = dx * uy - dy * ux;
            float horizonFade = Mth.clamp((dy + 0.10f) / 0.25f, 0.0f, 1.0f);
            float sAlpha = Mth.clamp(alpha * star[4] * horizonFade, 0.0f, 1.0f);
            if (sAlpha <= 0.02f) continue;

            buffer.addVertex(matrix, cx + (-ux - vx) * size, cy + (-uy - vy) * size, cz + (-uz - vz) * size).setColor(0.92f, 0.95f, 1.0f, sAlpha);
            buffer.addVertex(matrix, cx + (ux - vx) * size, cy + (uy - vy) * size, cz + (uz - vz) * size).setColor(0.92f, 0.95f, 1.0f, sAlpha);
            buffer.addVertex(matrix, cx + (ux + vx) * size, cy + (uy + vy) * size, cz + (uz + vz) * size).setColor(0.92f, 0.95f, 1.0f, sAlpha);
            buffer.addVertex(matrix, cx + (-ux + vx) * size, cy + (-uy + vy) * size, cz + (-uz + vz) * size).setColor(0.92f, 0.95f, 1.0f, sAlpha);
        }

        BufferUploader.drawWithShader(buffer.buildOrThrow());
        poseStack.popPose();
    }

    private static void renderMoon(PoseStack poseStack, ClientLevel level, float dayAngle, float alpha) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0f));
        poseStack.mulPose(Axis.XP.rotationDegrees(dayAngle));

        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, MOON_TEXTURE);

        int phase = level.getMoonPhase();
        int col = phase % 4, row = (phase / 4) % 2;
        float u0 = col / 4.0f, v0 = row / 2.0f, u1 = (col + 1) / 4.0f, v1 = (row + 1) / 2.0f;

        float size = 20.0f;
        Matrix4f matrix = poseStack.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(matrix, -size, -100.0f, size).setUv(u1, v1).setColor(1.0f, 1.0f, 1.0f, alpha);
        buffer.addVertex(matrix, size, -100.0f, size).setUv(u0, v1).setColor(1.0f, 1.0f, 1.0f, alpha);
        buffer.addVertex(matrix, size, -100.0f, -size).setUv(u0, v0).setColor(1.0f, 1.0f, 1.0f, alpha);
        buffer.addVertex(matrix, -size, -100.0f, -size).setUv(u1, v0).setColor(1.0f, 1.0f, 1.0f, alpha);

        BufferUploader.drawWithShader(buffer.buildOrThrow());
        poseStack.popPose();
    }

    private static void renderSun(PoseStack poseStack, float sunAngle, SunSpec spec, float rainFade) {
        float finalAlpha = Mth.clamp(spec.alpha * rainFade, 0.0f, 1.0f);
        if (finalAlpha <= 0.01f || spec.size <= 0.1f) {
            return;
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(spec.yawDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(spec.tiltDeg));
        poseStack.mulPose(Axis.XP.rotationDegrees(sunAngle));

        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, SUN_TEXTURE);

        float s = spec.size;
        Matrix4f matrix = poseStack.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(matrix, -s, 100.0f, -s).setUv(0.0f, 0.0f).setColor(spec.r, spec.g, spec.b, finalAlpha);
        buffer.addVertex(matrix, s, 100.0f, -s).setUv(1.0f, 0.0f).setColor(spec.r, spec.g, spec.b, finalAlpha);
        buffer.addVertex(matrix, s, 100.0f, s).setUv(1.0f, 1.0f).setColor(spec.r, spec.g, spec.b, finalAlpha);
        buffer.addVertex(matrix, -s, 100.0f, s).setUv(0.0f, 1.0f).setColor(spec.r, spec.g, spec.b, finalAlpha);

        BufferUploader.drawWithShader(buffer.buildOrThrow());
        poseStack.popPose();
    }

    private static float[][] generateStarPositions(int count) {
        RandomSource random = RandomSource.create(10842L);
        float[][] stars = new float[count][5];
        for (int i = 0; i < count; i++) {
            float x, y, z, distSq;
            do {
                x = random.nextFloat() * 2.0f - 1.0f;
                y = random.nextFloat() * 2.0f - 1.0f;
                z = random.nextFloat() * 2.0f - 1.0f;
                distSq = x * x + y * y + z * z;
            } while (distSq >= 1.0f || distSq < 0.01f);
            float invLen = 1.0f / Mth.sqrt(distSq);
            stars[i][0] = x * invLen;
            stars[i][1] = y * invLen;
            stars[i][2] = z * invLen;
            stars[i][3] = 0.11f + random.nextFloat() * 0.10f;
            stars[i][4] = 0.38f + random.nextFloat() * 0.45f;
        }
        return stars;
    }
}
