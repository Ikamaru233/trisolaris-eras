package com.trisolaris.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.trisolaris.compat.CompatManager;
import com.trisolaris.compat.CuriosCompat;
import com.trisolaris.feature.endgame.StellarManipulatorBlockEntity;
import com.trisolaris.network.ZoneSyncPayload;
import com.trisolaris.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Renders lightweight 3D translucent wireframe boundaries for Shelter Cores (dome),
 * Thermal Compressors (ring), Auto Maintainers (ring), and unformed Stellar Manipulator
 * 3x3x3 multiblock blueprints when holding Stellar Goggles or Era Almanac.
 */
public final class RangeOverlayRenderer {
    private static final double MAX_RENDER_DIST_SQ = 112.0 * 112.0;

    private RangeOverlayRenderer() {
    }

    public static boolean shouldRenderOverlays(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (main.is(ModItems.STELLAR_GOGGLES.get()) || off.is(ModItems.STELLAR_GOGGLES.get())
                || main.is(ModItems.ERA_ALMANAC.get()) || off.is(ModItems.ERA_ALMANAC.get())) {
            return true;
        }
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (head.is(ModItems.STELLAR_GOGGLES.get())) {
            return true;
        }
        return CompatManager.isCuriosLoaded()
                && CuriosCompat.hasEquippedCurio(player, ModItems.STELLAR_GOGGLES.get());
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || !shouldRenderOverlays(player)) {
            return;
        }
        if (!mc.level.dimension().location().equals(ClientZoneState.getDimension())) {
            return;
        }
        List<ZoneSyncPayload.ZoneEntry> zones = ClientZoneState.getZones();
        if (zones.isEmpty()) {
            return;
        }

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Matrix4f mat = poseStack.last().pose();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        boolean anyVertex = false;

        for (ZoneSyncPayload.ZoneEntry entry : zones) {
            BlockPos pos = entry.pos();
            if (pos.distToCenterSqr(camPos.x, camPos.y, camPos.z) > MAX_RENDER_DIST_SQ) {
                continue;
            }
            float cx = pos.getX() + 0.5f;
            float cy = pos.getY() + 0.5f;
            float cz = pos.getZ() + 0.5f;
            float r = Math.max(1, entry.radius());

            switch (entry.kind()) {
                case ZoneSyncPayload.KIND_SHELTER -> {
                    // Cyan dome wireframe: base ring + mid ring + 4 arched meridians
                    drawHorizontalRing(buf, mat, cx, cy, cz, r, 48, 0.22f, 0.78f, 0.98f, 0.75f);
                    drawHorizontalRing(buf, mat, cx, cy + r * 0.55f, cz, r * 0.835f, 36, 0.22f, 0.78f, 0.98f, 0.45f);
                    for (int i = 0; i < 4; i++) {
                        drawMeridianArc(buf, mat, cx, cy, cz, r, (float) (i * Math.PI * 0.5), 24, 0.22f, 0.78f, 0.98f, 0.55f);
                    }
                    anyVertex = true;
                }
                case ZoneSyncPayload.KIND_THERMAL_HEAT -> {
                    drawHorizontalRing(buf, mat, cx, cy + 0.2f, cz, r, 36, 0.98f, 0.48f, 0.14f, 0.75f);
                    drawHorizontalRing(buf, mat, cx, cy + 3.0f, cz, r, 36, 0.98f, 0.48f, 0.14f, 0.35f);
                    anyVertex = true;
                }
                case ZoneSyncPayload.KIND_THERMAL_COOL -> {
                    drawHorizontalRing(buf, mat, cx, cy + 0.2f, cz, r, 36, 0.35f, 0.82f, 1.0f, 0.75f);
                    drawHorizontalRing(buf, mat, cx, cy + 3.0f, cz, r, 36, 0.35f, 0.82f, 1.0f, 0.35f);
                    anyVertex = true;
                }
                case ZoneSyncPayload.KIND_MAINTAINER -> {
                    drawHorizontalRing(buf, mat, cx, cy + 0.3f, cz, r, 40, 0.98f, 0.82f, 0.20f, 0.72f);
                    anyVertex = true;
                }
                case ZoneSyncPayload.KIND_STELLAR_BLUEPRINT -> {
                    // Draw 16 ghost wireframe cubes for missing Orbital Coil Frames in the 3x3x3 Stellar Manipulator multiblock
                    for (BlockPos offset : StellarManipulatorBlockEntity.MULTIBLOCK_FRAME_OFFSETS) {
                        BlockPos target = pos.offset(offset);
                        if (!mc.level.getBlockState(target).is(com.trisolaris.registry.ModBlocks.ORBITAL_COIL_FRAME.get())) {
                            drawWireBox(buf, mat, target.getX() + 0.04f, target.getY() + 0.04f, target.getZ() + 0.04f,
                                    target.getX() + 0.96f, target.getY() + 0.96f, target.getZ() + 0.96f,
                                    0.78f, 0.38f, 1.0f, 0.85f);
                            anyVertex = true;
                        }
                    }
                }
            }
        }

        var mesh = buf.build();
        if (mesh != null) {
            if (anyVertex) {
                BufferUploader.drawWithShader(mesh);
            } else {
                mesh.close();
            }
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static void drawHorizontalRing(BufferBuilder buf, Matrix4f mat, float cx, float cy, float cz,
                                           float radius, int segs, float r, float g, float b, float a) {
        for (int i = 0; i < segs; i++) {
            double a1 = (i / (double) segs) * Math.PI * 2.0;
            double a2 = ((i + 1) / (double) segs) * Math.PI * 2.0;
            buf.addVertex(mat, cx + (float) (Math.cos(a1) * radius), cy, cz + (float) (Math.sin(a1) * radius)).setColor(r, g, b, a);
            buf.addVertex(mat, cx + (float) (Math.cos(a2) * radius), cy, cz + (float) (Math.sin(a2) * radius)).setColor(r, g, b, a);
        }
    }

    private static void drawMeridianArc(BufferBuilder buf, Matrix4f mat, float cx, float cy, float cz,
                                        float radius, float azimuth, int segs, float r, float g, float b, float a) {
        float cosAz = (float) Math.cos(azimuth);
        float sinAz = (float) Math.sin(azimuth);
        for (int i = 0; i < segs; i++) {
            double e1 = (i / (double) segs) * Math.PI;
            double e2 = ((i + 1) / (double) segs) * Math.PI;
            float hr1 = (float) (Math.cos(e1) * radius);
            float vy1 = (float) (Math.sin(e1) * radius);
            float hr2 = (float) (Math.cos(e2) * radius);
            float vy2 = (float) (Math.sin(e2) * radius);
            buf.addVertex(mat, cx + cosAz * hr1, cy + vy1, cz + sinAz * hr1).setColor(r, g, b, a);
            buf.addVertex(mat, cx + cosAz * hr2, cy + vy2, cz + sinAz * hr2).setColor(r, g, b, a);
        }
    }

    private static void drawWireBox(BufferBuilder buf, Matrix4f mat,
                                    float x0, float y0, float z0, float x1, float y1, float z1,
                                    float r, float g, float b, float a) {
        // Bottom rectangle
        line(buf, mat, x0, y0, z0, x1, y0, z0, r, g, b, a);
        line(buf, mat, x1, y0, z0, x1, y0, z1, r, g, b, a);
        line(buf, mat, x1, y0, z1, x0, y0, z1, r, g, b, a);
        line(buf, mat, x0, y0, z1, x0, y0, z0, r, g, b, a);
        // Top rectangle
        line(buf, mat, x0, y1, z0, x1, y1, z0, r, g, b, a);
        line(buf, mat, x1, y1, z0, x1, y1, z1, r, g, b, a);
        line(buf, mat, x1, y1, z1, x0, y1, z1, r, g, b, a);
        line(buf, mat, x0, y1, z1, x0, y1, z0, r, g, b, a);
        // 4 Verticals
        line(buf, mat, x0, y0, z0, x0, y1, z0, r, g, b, a);
        line(buf, mat, x1, y0, z0, x1, y1, z0, r, g, b, a);
        line(buf, mat, x1, y0, z1, x1, y1, z1, r, g, b, a);
        line(buf, mat, x0, y0, z1, x0, y1, z1, r, g, b, a);
    }

    private static void line(BufferBuilder buf, Matrix4f mat,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float r, float g, float b, float a) {
        buf.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        buf.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
    }
}
