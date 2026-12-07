package com.trisolaris.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.trisolaris.config.ClientConfig;
import com.trisolaris.data.EraSavedData;
import com.trisolaris.era.CryoEra;
import com.trisolaris.era.EclipseEra;
import com.trisolaris.era.EmpEra;
import com.trisolaris.era.ScorchEra;
import com.trisolaris.era.StableEra;
import com.trisolaris.era.ZeroGEra;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * Deep-space industrial HUD:
 * 1) Top-left compact card: Era colored badge + Era name + MM:SS + Chaos progress bar + flashing Outpost Alert indicator.
 * 2) Above-hotbar dynamic bars: smoothly rendered ONLY when hypothermia / heatstroke / static / dehydrated / 60s respawn grace is active.
 */
public final class EraHudOverlay {
    private static final ResourceLocation POWDER_SNOW_OUTLINE =
            ResourceLocation.withDefaultNamespace("textures/misc/powder_snow_outline.png");

    private EraHudOverlay() {
    }

    public static void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) {
            return;
        }

        if (ClientConfig.isThermalOverlaysEnabled()) {
            renderThermalScreenOverlays(guiGraphics);
        }

        if (!ClientConfig.isHudEnabled()) {
            return;
        }

        if (!mc.getDebugOverlay().showDebugScreen()) {
            renderTopLeftCard(guiGraphics, mc);
        }
        renderHotbarStatusBars(guiGraphics, mc);
    }

    private static void renderThermalScreenOverlays(GuiGraphics g) {
        int w = g.guiWidth();
        int h = g.guiHeight();

        // 1. Cryo frost border using vanilla Powder Snow outline texture
        float hypo = ClientEraState.getHypothermia();
        if (hypo > 1.0f) {
            float alpha = Mth.clamp((hypo / 100.0f) * 0.85f, 0.0f, 0.85f);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            g.setColor(0.85f, 0.95f, 1.0f, alpha);
            g.blit(POWDER_SNOW_OUTLINE, 0, 0, -90, 0.0f, 0.0f, w, h, w, h);
            g.setColor(1.0f, 1.0f, 1.0f, 1.0f);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }

        // 2. Scorch heatstroke fiery amber-crimson edge vignette with gentle pulse
        float heat = ClientEraState.getHeatstroke();
        if (heat > 1.0f) {
            float pulse = 0.88f + 0.12f * Mth.sin((System.currentTimeMillis() % 1800L) / 1800.0f * Mth.TWO_PI);
            float intensity = Mth.clamp((heat / 100.0f) * 0.55f * pulse, 0.0f, 0.60f);
            int thickness = Math.max(14, Math.min(w, h) / 6);
            int steps = 6;
            for (int i = 0; i < steps; i++) {
                float frac = 1.0f - (i / (float) steps);
                int a = Mth.clamp(Math.round(intensity * frac * frac * 255.0f), 0, 255);
                if (a <= 0) continue;
                int col = (a << 24) | 0xFF5510;
                int band = Math.max(2, thickness / steps);
                int inset = i * band;
                // Top & bottom bands
                g.fill(inset, inset, w - inset, inset + band, col);
                g.fill(inset, h - inset - band, w - inset, h - inset, col);
                // Left & right bands
                g.fill(inset, inset + band, inset + band, h - inset - band, col);
                g.fill(w - inset - band, inset + band, w - inset, h - inset - band, col);
            }
        }
    }

    private static void renderTopLeftCard(GuiGraphics guiGraphics, Minecraft mc) {
        Font font = mc.font;
        ResourceLocation currentEraId = ClientEraState.getCurrentEraId();
        int accent = eraAccentColor(currentEraId);
        Component eraName = eraDisplayName(currentEraId);
        long timeMs = System.currentTimeMillis();
        boolean blink = ((timeMs / 450) % 2) == 0;
        int precision = ClientEraState.getCalendarPrecision();
        boolean inOmen = ClientEraState.isInOmenWindow();
        String timer = formatHudTimer(ClientEraState.getRemainingTicks(), precision, inOmen);
        int timerColor = timerDisplayColor(ClientEraState.getRemainingTicks(), precision, inOmen, blink);
        int chaosInt = Math.round(ClientEraState.getChaosLevel());
        int alerts = ClientEraState.getOutpostAlertCount();
        boolean singleStar = ClientEraState.isSingleStarMode();
        boolean greatRip = ClientEraState.isGreatRipActive();
        boolean fastForward = ClientEraState.isFastForwardActive();

        int x0 = ClientConfig.getHudX();
        int y0 = ClientConfig.getHudY();
        int panelW = 156;
        int extraRows = 0;
        if (greatRip) extraRows++;
        if (fastForward) extraRows++;
        if (singleStar) extraRows++;
        if (alerts > 0) extraRows++;
        int panelH = 38 + extraRows * 11;

        // Deep-space translucent panel (#CC1B2028) + #3A4659 border + colored era stripe
        guiGraphics.fill(x0, y0, x0 + panelW, y0 + panelH, 0xCC1B2028);
        guiGraphics.fill(x0, y0, x0 + 3, y0 + panelH, accent);
        guiGraphics.fill(x0, y0, x0 + panelW, y0 + 1, 0xFF3A4659);
        guiGraphics.fill(x0, y0 + panelH - 1, x0 + panelW, y0 + panelH, 0xFF3A4659);
        guiGraphics.fill(x0 + panelW - 1, y0, x0 + panelW, y0 + panelH, 0xFF3A4659);

        // Colored era icon glyph box (8x8)
        int iconX = x0 + 7;
        int iconY = y0 + 6;
        guiGraphics.fill(iconX, iconY, iconX + 8, iconY + 8, 0xFF10151E);
        guiGraphics.fill(iconX + 1, iconY + 1, iconX + 7, iconY + 7, accent);
        guiGraphics.fill(iconX + 2, iconY + 2, iconX + 5, iconY + 5, 0x88FFFFFF);

        // Era name & MM:SS timer (strictly truncated before timer so long locale names never collide)
        int timerW = font.width(timer);
        int maxEraW = Math.max(40, panelW - 19 - timerW - 10);
        String eraStr = eraName.getString();
        if (font.width(eraStr) > maxEraW) {
            eraStr = font.plainSubstrByWidth(eraStr, Math.max(0, maxEraW - font.width(".."))) + "..";
        }
        guiGraphics.drawString(font, eraStr, iconX + 12, y0 + 6, accent, true);
        guiGraphics.drawString(font, timer, x0 + panelW - timerW - 6, y0 + 6, timerColor, true);

        // Chaos progress bar (requires Chaos Orrery unless unlocked via config)
        int barX = x0 + 7;
        int barY = y0 + 18;
        int barW = panelW - 14;
        int barTrackY = barY + 10;
        guiGraphics.fill(barX, barTrackY, barX + barW, barTrackY + 4, 0xFF0F141C);
        if (ClientEraState.isChaosTelemetryUnlocked()) {
            float delta = ClientEraState.getLastChaosDelta();
            String trend = delta > 0.1f ? " §c↑" : (delta < -0.1f ? " §a↓" : "");
            Component chaosLabel = Component.translatable("hud.trisolaris_eras.chaos", chaosInt)
                    .append(Component.literal(trend));
            guiGraphics.drawString(font, chaosLabel, barX, barY, chaosInt >= 70 ? 0xFFFCA5A5 : 0xFF94A3B8, false);
            float maxChaos = ClientEraState.isChaosLockBroken() ? 100.0f : 85.0f;
            int filled = Math.round(barW * Mth.clamp(ClientEraState.getChaosLevel() / maxChaos, 0.0f, 1.0f));
            int chaosColor = chaosInt >= 80 ? 0xFFEF4444 : (chaosInt >= 50 ? 0xFFF59E0B : 0xFF38BDF8);
            if (filled > 0) {
                guiGraphics.fill(barX, barTrackY, barX + filled, barTrackY + 4, chaosColor);
            }
        } else {
            String lockedStr = Component.translatable("hud.trisolaris_eras.chaos_locked").getString();
            if (font.width(lockedStr) > barW) lockedStr = font.plainSubstrByWidth(lockedStr, barW - 4) + "..";
            guiGraphics.drawString(font, lockedStr, barX, barY, 0xFF64748B, false);
        }

        int cursorY = barTrackY + 8;

        if (greatRip) {
            String t = Component.translatable("hud.trisolaris_eras.great_rip").getString();
            if (font.width(t) > barW) t = font.plainSubstrByWidth(t, barW - 4) + "..";
            guiGraphics.drawString(font, t, barX, cursorY, blink ? 0xFFFF4444 : 0xFFFFAA44, true);
            cursorY += 11;
        }
        if (fastForward) {
            String t = Component.translatable("hud.trisolaris_eras.fast_forward").getString();
            if (font.width(t) > barW) t = font.plainSubstrByWidth(t, barW - 4) + "..";
            guiGraphics.drawString(font, t, barX, cursorY, 0xFF38BDF8, true);
            cursorY += 11;
        }
        if (singleStar) {
            String t = Component.translatable("hud.trisolaris_eras.single_star").getString();
            if (font.width(t) > barW) t = font.plainSubstrByWidth(t, barW - 4) + "..";
            guiGraphics.drawString(font, t, barX, cursorY, 0xFFFACC15, true);
            cursorY += 11;
        }
        if (alerts > 0) {
            int dotCol = blink ? 0xFFEF4444 : 0xFF7F1D1D;
            guiGraphics.fill(barX, cursorY + 2, barX + 4, cursorY + 6, dotCol);
            String t = Component.translatable("hud.trisolaris_eras.outpost_alerts", alerts).getString();
            if (font.width(t) > barW - 7) t = font.plainSubstrByWidth(t, barW - 11) + "..";
            guiGraphics.drawString(font, t, barX + 7, cursorY, blink ? 0xFFF87171 : 0xFFFCA5A5, true);
        }
    }

    private static void renderHotbarStatusBars(GuiGraphics guiGraphics, Minecraft mc) {
        Font font = mc.font;
        List<StatusBar> bars = new ArrayList<>();

        if (ClientEraState.isDehydrated()) {
            bars.add(new StatusBar(Component.translatable("hud.trisolaris_eras.dehydrated"), 1.0f, 0xFFEAB308));
        }
        if (ClientEraState.getRespawnGraceTicks() > 0) {
            int sec = Math.max(1, ClientEraState.getRespawnGraceTicks() / 20);
            float ratio = Mth.clamp(ClientEraState.getRespawnGraceTicks() / 1200.0f, 0.0f, 1.0f);
            bars.add(new StatusBar(Component.translatable("hud.trisolaris_eras.respawn_grace", sec), ratio, 0xFF22C55E));
        }
        if (ClientEraState.getHypothermia() > 0.5f) {
            float v = ClientEraState.getHypothermia();
            bars.add(new StatusBar(Component.translatable("hud.trisolaris_eras.hypothermia", Math.round(v)), v / 100.0f, 0xFF38BDF8));
        }
        if (ClientEraState.getHeatstroke() > 0.5f) {
            float v = ClientEraState.getHeatstroke();
            bars.add(new StatusBar(Component.translatable("hud.trisolaris_eras.heatstroke", Math.round(v)), v / 100.0f, 0xFFF97316));
        }
        if (ClientEraState.getStaticCharge() > 0.5f) {
            float v = ClientEraState.getStaticCharge();
            bars.add(new StatusBar(Component.translatable("hud.trisolaris_eras.static", Math.round(v)), v / 100.0f, 0xFFA855F7));
        }

        if (bars.isEmpty()) {
            return;
        }

        int screenW = guiGraphics.guiWidth();
        int screenH = guiGraphics.guiHeight();
        int barW = 140;
        int x0 = (screenW - barW) / 2;
        int y = screenH - 56; // cleanly above health/armor/hotbar

        for (StatusBar bar : bars) {
            y -= 16;
            guiGraphics.fill(x0 - 2, y - 2, x0 + barW + 2, y + 13, 0xBB141922);
            guiGraphics.fill(x0 - 2, y - 2, x0 + barW + 2, y - 1, 0xFF3A4659);
            int labelW = font.width(bar.label);
            guiGraphics.drawString(font, bar.label, x0 + (barW - labelW) / 2, y, bar.color, true);
            guiGraphics.fill(x0, y + 9, x0 + barW, y + 12, 0xFF0A0D12);
            int fill = Math.round(barW * Mth.clamp(bar.ratio, 0.0f, 1.0f));
            if (fill > 0) {
                guiGraphics.fill(x0, y + 9, x0 + fill, y + 12, bar.color);
            }
        }
    }

    public static Component eraDisplayName(ResourceLocation eraId) {
        if (StableEra.ID.equals(eraId)) return Component.translatable("era.trisolaris_eras.stable");
        if (CryoEra.ID.equals(eraId)) return Component.translatable("era.trisolaris_eras.cryo");
        if (ScorchEra.ID.equals(eraId)) return Component.translatable("era.trisolaris_eras.scorch");
        if (ZeroGEra.ID.equals(eraId)) return Component.translatable("era.trisolaris_eras.zero_g");
        if (EclipseEra.ID.equals(eraId)) return Component.translatable("era.trisolaris_eras.eclipse");
        if (EmpEra.ID.equals(eraId)) return Component.translatable("era.trisolaris_eras.emp");
        return Component.translatable("era.trisolaris_eras.unknown");
    }

    public static int eraAccentColor(ResourceLocation eraId) {
        if (CryoEra.ID.equals(eraId)) return 0xFF38BDF8;
        if (ScorchEra.ID.equals(eraId)) return 0xFFF97316;
        if (ZeroGEra.ID.equals(eraId)) return 0xFFF59E0B;
        if (EclipseEra.ID.equals(eraId)) return 0xFFA855F7;
        if (EmpEra.ID.equals(eraId)) return 0xFF60A5FA;
        return 0xFF4ADE80;
    }

    public static String formatTicksAsMmSs(int ticks) {
        int totalSeconds = Math.max(0, ticks / 20);
        return String.format("%02d:%02d", totalSeconds / 60, totalSeconds % 60);
    }

    public static String formatCoarseBucket(int remainingTicks, boolean inOmen) {
        if (remainingTicks < 1200) return "<1m";
        if (remainingTicks < 2400) return "<2m";
        if (remainingTicks < 6000) return "2-5m";
        if (remainingTicks < 12000) return "5-10m";
        return ">10m";
    }

    public static String formatMinuteEstimate(int remainingTicks) {
        if (remainingTicks <= 2400) {
            return formatTicksAsMmSs(remainingTicks);
        }
        int mins = Math.max(2, (remainingTicks + 600) / 1200);
        return "≈" + mins + "m";
    }

    public static String formatHudTimer(int remainingTicks, int precision, boolean inOmen) {
        return switch (precision) {
            case EraSavedData.PRECISION_ETERNAL -> "∞";
            case EraSavedData.PRECISION_EXACT -> formatTicksAsMmSs(remainingTicks);
            case EraSavedData.PRECISION_MINUTE -> formatMinuteEstimate(remainingTicks);
            case EraSavedData.PRECISION_COARSE -> formatCoarseBucket(remainingTicks, inOmen);
            default -> inOmen ? Component.translatable("hud.trisolaris_eras.timer_imminent").getString() : "??:??";
        };
    }

    private static int timerDisplayColor(int remainingTicks, int precision, boolean inOmen, boolean blink) {
        return switch (precision) {
            case EraSavedData.PRECISION_ETERNAL -> 0xFFFACC15;
            case EraSavedData.PRECISION_EXACT -> 0xFFE2E8F0;
            case EraSavedData.PRECISION_MINUTE -> remainingTicks <= 2400 ? 0xFFE2E8F0 : 0xFF7DD3FC;
            case EraSavedData.PRECISION_COARSE -> inOmen ? (blink ? 0xFFF87171 : 0xFFF59E0B)
                    : (remainingTicks < 2400 ? 0xFFF59E0B : 0xFFCBD5E1);
            default -> inOmen ? (blink ? 0xFFF87171 : 0xFFF59E0B) : 0xFF94A3B8;
        };
    }

    private record StatusBar(Component label, float ratio, int color) {
    }
}
