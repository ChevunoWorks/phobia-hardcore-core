package cl.hardcorechile.hud;

import net.blay09.mods.hardcorerevival.PlayerHardcoreRevivalManager;
import net.blay09.mods.hardcorerevival.client.HardcoreRevivalClient;
import net.blay09.mods.hardcorerevival.config.HardcoreRevivalConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * AAA Game-UI Renderer for Hardcore Chile HUD v2.0.
 * Hand-crafted Pixel-Art Hearts, DEDsafio-inspired Shattered Heart physics,
 * Angelic Wing & Halo Resurrection Banner, 3-Lives & Classic Modes, Zero-Void Loading, Smooth Zoom.
 */
public final class HardcoreHudRenderer {

    // Obsidian & Burnished Gold / Celestial Palette
    private static final int BG_TOP        = 0xDC0B0D13;
    private static final int BG_BOTTOM     = 0xCE131722;
    private static final int BORDER_OUTER  = 0xEE050609;
    private static final int BORDER_INNER  = 0xFF232938;
    private static final int HIGHLIGHT_TOP = 0x26FFFFFF;

    private static final int CRIMSON       = 0xFFD1343C;
    private static final int CRIMSON_BRIGHT= 0xFFFF4D58;
    private static final int CRIMSON_DARK  = 0xFF6B141A;
    private static final int CRIMSON_PILL  = 0xCC7F1B22;
    private static final int GOLD          = 0xFFE3B353;
    private static final int GOLD_BRIGHT   = 0xFFFFE599;
    private static final int GOLD_MUTED    = 0xFFA6813B;
    private static final int CELESTIAL     = 0xFFFFF4CC;
    private static final int IVORY         = 0xFFF3EFE6;
    private static final int SLATE_TEXT    = 0xFF9AA3B5;
    private static final int SLATE_DIM     = 0xFF626B7D;
    private static final int SLATE_PILL    = 0xAA181D29;
    private static final int ONLINE_GREEN  = 0xFF3CD47A;

    // 7x6 crisp pixel-art mini heart bitmask (1=outline, 2=fill, 3=highlight)
    private static final int[][] HEART_7X6 = {
        {0, 2, 2, 0, 2, 2, 0},
        {2, 3, 2, 2, 2, 2, 2},
        {2, 2, 2, 2, 2, 2, 2},
        {0, 2, 2, 2, 2, 2, 0},
        {0, 0, 2, 2, 2, 0, 0},
        {0, 0, 0, 2, 0, 0, 0}
    };

    // 11x10 crisp large pixel-art heart for cinematic shatter banner (1=outline, 2=crimson, 3=highlight, 4=deep shade)
    private static final int[][] HEART_11X10 = {
        {0, 0, 1, 1, 0, 0, 0, 1, 1, 0, 0},
        {0, 1, 2, 2, 1, 0, 1, 2, 2, 1, 0},
        {1, 2, 3, 3, 2, 1, 2, 2, 2, 4, 1},
        {1, 2, 3, 2, 2, 2, 2, 2, 2, 4, 1},
        {1, 2, 2, 2, 2, 2, 2, 2, 4, 4, 1},
        {0, 1, 2, 2, 2, 2, 2, 4, 4, 1, 0},
        {0, 0, 1, 2, 2, 2, 4, 4, 1, 0, 0},
        {0, 0, 0, 1, 2, 4, 4, 1, 0, 0, 0},
        {0, 0, 0, 0, 1, 4, 1, 0, 0, 0, 0},
        {0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0}
    };

    // 12x9 single angelic wing bitmask (drawn mirrored left & right for 100% symmetry!)
    // 1=gold trim, 2=ivory feather, 3=radiant core
    private static final int[][] WING_HALF = {
        {0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1},
        {0, 0, 0, 0, 1, 1, 1, 2, 3, 3, 2, 1},
        {0, 0, 1, 1, 2, 2, 3, 3, 2, 2, 1, 0},
        {1, 1, 2, 3, 3, 2, 2, 2, 1, 1, 0, 0},
        {0, 1, 2, 2, 2, 2, 1, 1, 0, 0, 0, 0},
        {0, 0, 1, 2, 2, 1, 1, 0, 0, 0, 0, 0},
        {0, 0, 0, 1, 2, 1, 0, 0, 0, 0, 0, 0},
        {0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0},
        {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}
    };

    private HardcoreHudRenderer() {}

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        HardcoreHudState state = HardcoreHudState.INSTANCE;
        state.update(mc);

        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        boolean hideHud = mc.options.hideGui || mc.getDebugOverlay().showDebugScreen();

        // 0. Sleek Zoom Indicator Pill
        if (!hideHud && HardcoreZoomController.INSTANCE.isActivelyZooming() && state.loadingAlpha < 0.5f) {
            renderZoomPill(g, mc.font, sw, sh);
        }

        // 0b. Non-blocking Downed Crawl HUD Bar (works even if scoreboard hidden!)
        if (!hideHud && mc.player != null && PlayerHardcoreRevivalManager.isKnockedOut(mc.player) && state.loadingAlpha < 0.7f) {
            renderDownedCrawlHud(g, mc, mc.font, sw, sh, state.elapsedSeconds);
        }

        if (!state.active && state.loadingAlpha <= 0.01f) {
            return;
        }

        // 1. Atmospheric Edge Blooms (Blood Moon / Life Lost crimson / Angelic golden-ivory)
        if (state.loadingAlpha < 0.9f) {
            if (state.bloodMoonVignette > 0.01f) {
                renderEdgeBloom(g, sw, sh, 0x7A0912, state.bloodMoonVignette, state.elapsedSeconds, 38, 52f);
            }
            if (state.lifeLostFlashAlpha > 0.01f) {
                float decay = Math.max(0.25f, 1f - state.bannerAge * 0.25f);
                renderEdgeBloom(g, sw, sh, 0x9E0E18, state.lifeLostFlashAlpha * decay, state.elapsedSeconds * 2.2f, 44, 78f);
            }
            if (state.angelGlowAlpha > 0.01f) {
                renderAngelScreenBloom(g, sw, sh, state.angelGlowAlpha, state.elapsedSeconds);
            }
        }

        // 2. Top-Right Compact Obsidian Card (3-Lives Hearts OR Classic Death Count + Skin Portraits)
        if (!hideHud && state.active && state.loadingAlpha < 0.85f) {
            renderLeaderboardCard(g, mc.font, sw, state);
        }

        // 3. Top-Center Cinematic Event Banners (positioned safely below Jade!)
        if (!hideHud && state.bannerAlpha > 0.01f && state.loadingAlpha < 0.8f) {
            renderEventBanner(g, mc.font, sw, sh, state);
        }

        // 4. Full-Screen Zero-Void World Transition Loading Overlay
        if (state.loadingAlpha > 0.01f) {
            renderLoadingOverlay(g, mc.font, sw, sh, state);
        }
    }

    // =========================================================================
    // COMPONENT 1: TOP-RIGHT COMPACT OBSIDIAN CARD (3-LIVES OR CLASSIC MODE)
    // =========================================================================
    private static void renderLeaderboardCard(GuiGraphics g, Font font, int sw, HardcoreHudState state) {
        List<HardcoreHudState.PlayerRow> rows = state.getPlayerRows();
        int visibleRows = Math.min(rows.size(), 8);
        boolean livesUi = state.livesMode > 0;

        int maxNameW = 54;
        for (int i = 0; i < visibleRows; i++) {
            maxNameW = Math.max(maxNameW, font.width(rows.get(i).name()));
        }
        int rightColW = livesUi ? (state.livesMode * 9 + 24) : 26;
        int panelW = Math.max(146, Math.min(190, 8 + 14 + 6 + maxNameW + rightColW));

        int headerH = 18;
        int statsH = 13;
        int rowH = 16;
        int paddingBottom = 4;
        int panelH = headerH + statsH + 4 + Math.max(1, visibleRows) * rowH + paddingBottom;

        int x = sw - panelW - 6;
        int y = 6;

        int accent = state.eventId == HardcoreHudState.EVENT_BLOOD_MOON ? CRIMSON
                : (state.eventId == HardcoreHudState.EVENT_ANGEL_REVIVE ? GOLD_BRIGHT : GOLD);
        drawObsidianPanelAlpha(g, x, y, panelW, panelH, accent, 0.88f);

        // Header Row
        drawPixelDiamond(g, x + 7, y + 9, 2, livesUi ? CRIMSON_BRIGHT : CRIMSON);
        g.drawString(font, livesUi ? "HARDCORE 3V" : "HARDCORE", x + 13, y + 6, IVORY, true);

        String attemptTag = "#" + state.attempt;
        int tagW = font.width(attemptTag) + 8;
        int tagX = x + panelW - tagW - 5;
        int tagY = y + 4;
        g.fill(tagX, tagY, tagX + tagW, tagY + 10, 0xCC1B1510);
        drawBorder1px(g, tagX, tagY, tagW, 10, GOLD_MUTED);
        g.drawString(font, attemptTag, tagX + 4, tagY + 1, GOLD, false);

        // Telemetry strip: DIA X | REC Yd
        int stripY = y + headerH;
        g.fill(x + 2, stripY, x + panelW - 2, stripY + statsH, 0x5507080C);
        g.fill(x + 2, stripY, x + panelW - 2, stripY + 1, 0x20FFFFFF);

        String dayLabel = "DIA ";
        String dayVal = String.valueOf(state.currentDay);
        g.drawString(font, dayLabel, x + 6, stripY + 3, SLATE_TEXT, false);
        g.drawString(font, dayVal, x + 6 + font.width(dayLabel), stripY + 3, IVORY, false);

        String recLabel = "REC ";
        String recVal = state.recordDays + "d";
        int recTotalW = font.width(recLabel) + font.width(recVal);
        int recX = x + panelW - recTotalW - 6;
        g.drawString(font, recLabel, recX, stripY + 3, SLATE_TEXT, false);
        g.drawString(font, recVal, recX + font.width(recLabel), stripY + 3, GOLD, false);

        int divY = stripY + statsH;
        g.fill(x + 5, divY, x + panelW - 5, divY + 1, 0x44C83238);

        int rowStartY = divY + 3;
        if (visibleRows == 0) {
            g.drawCenteredString(font, "Esperando...", x + panelW / 2, rowStartY + 3, SLATE_DIM);
            return;
        }

        for (int i = 0; i < visibleRows; i++) {
            HardcoreHudState.PlayerRow row = rows.get(i);
            int ry = rowStartY + i * rowH;

            boolean dangerRow = livesUi ? (row.lives() <= 1 && row.online()) : (state.topDeaths > 0 && row.deaths() == state.topDeaths);
            if (dangerRow) {
                g.fill(x + 3, ry, x + panelW - 3, ry + rowH - 1, 0x24D1343C);
                g.fill(x + 3, ry, x + 5, ry + rowH - 1, CRIMSON);
            } else if (i % 2 == 1) {
                g.fill(x + 3, ry, x + panelW - 3, ry + rowH - 1, 0x0EFFFFFF);
            }

            int avX = x + 7;
            int avY = ry + 2;
            drawSkinPortrait(g, font, row.name(), row.skin(), row.online(), avX, avY, 11, dangerRow);

            int nameX = avX + 15;
            int nameColor = row.online() ? (dangerRow ? 0xFFFFD8C8 : IVORY) : SLATE_DIM;
            String displayName = font.plainSubstrByWidth(row.name(), panelW - rightColW - 26);
            g.drawString(font, displayName, nameX, ry + 4, nameColor, true);

            if (livesUi) {
                // Draw subtle death count badge + 3 crisp 7x6 pixel-art hearts
                int heartsW = state.livesMode * 9 - 2;
                int hx = x + panelW - heartsW - 6;
                int hy = ry + 5;
                String dStr = String.valueOf(row.deaths());
                int dW = Math.max(12, font.width(dStr) + 6);
                int dX = hx - dW - 4;
                int dY = ry + 3;
                boolean isTop = state.topDeaths > 0 && row.deaths() == state.topDeaths;
                g.fill(dX, dY, dX + dW, dY + 10, isTop ? CRIMSON_PILL : SLATE_PILL);
                drawBorder1px(g, dX, dY, dW, 10, isTop ? GOLD_MUTED : 0xFF282F40);
                g.drawCenteredString(font, dStr, dX + dW / 2, dY + 1, isTop ? IVORY : SLATE_TEXT);

                for (int hIdx = 0; hIdx < state.livesMode; hIdx++) {
                    boolean alive = hIdx < row.lives();
                    boolean pulseLast = alive && row.lives() == 1 && (Mth.sin(state.elapsedSeconds * 7f) > 0f);
                    drawMiniHeart7x6(g, hx + hIdx * 9, hy, alive, pulseLast);
                }
            } else {
                String countStr = String.valueOf(row.deaths());
                int pillW = Math.max(16, font.width(countStr) + 8);
                int pillX = x + panelW - pillW - 5;
                int pillY = ry + 2;
                int pillBg = dangerRow ? CRIMSON_PILL : (row.deaths() > 0 ? 0x9935181C : SLATE_PILL);
                int pillBorder = dangerRow ? GOLD : (row.deaths() > 0 ? CRIMSON_DARK : 0xFF282F40);
                int pillText = dangerRow ? IVORY : (row.deaths() > 0 ? 0xFFF0989C : SLATE_TEXT);

                g.fill(pillX, pillY, pillX + pillW, pillY + 11, pillBg);
                drawBorder1px(g, pillX, pillY, pillW, 11, pillBorder);
                g.drawCenteredString(font, countStr, pillX + pillW / 2, pillY + 2, pillText);
            }
        }
    }

    private static void drawSkinPortrait(GuiGraphics g, Font font, String name, PlayerSkin skin,
                                         boolean online, int x, int y, int size, boolean highlightGold) {
        int frameColor = highlightGold ? GOLD : (online ? 0xFF3A4357 : 0xFF222733);
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, frameColor);
        g.fill(x, y, x + size, y + size, 0xFF12151E);

        if (skin != null) {
            PlayerFaceRenderer.draw(g, skin, x, y, size);
            if (!online) {
                g.fill(x, y, x + size, y + size, 0x660A0D14);
            }
        } else {
            String initial = (name == null || name.isEmpty()) ? "?" : name.substring(0, 1).toUpperCase();
            g.drawCenteredString(font, initial, x + size / 2, y + Math.max(1, (size - 8) / 2), SLATE_TEXT);
        }

        if (size <= 12) {
            int dotX = x + size - 2;
            int dotY = y + size - 2;
            g.fill(dotX - 1, dotY - 1, dotX + 3, dotY + 3, BORDER_OUTER);
            g.fill(dotX, dotY, dotX + 2, dotY + 2, online ? ONLINE_GREEN : 0xFF474F61);
        }
    }

    // =========================================================================
    // COMPONENT 2: AAA CINEMATIC EVENT BANNERS (SHATTERED HEART, ANGELIC REVIVE)
    // =========================================================================
    private static void renderEventBanner(GuiGraphics g, Font font, int sw, int sh, HardcoreHudState state) {
        int ev = state.eventId != HardcoreHudState.EVENT_NONE ? state.eventId : state.lastActiveEventId;
        if (ev == HardcoreHudState.EVENT_NONE) return;

        float easedSlide = easeOutCubic(state.bannerSlide);
        float alpha = easeOutCubic(state.bannerAlpha);
        int aByte = Math.max(0, Math.min(255, (int) (alpha * 255f)));
        if (aByte < 6) return;

        if (ev == HardcoreHudState.EVENT_LIFE_LOST) {
            renderLifeLostCinematic(g, font, sw, state, easedSlide, alpha, aByte);
            return;
        }
        if (ev == HardcoreHudState.EVENT_ANGEL_REVIVE) {
            renderAngelReviveCinematic(g, font, sw, state, easedSlide, alpha, aByte);
            return;
        }
        if (ev == HardcoreHudState.EVENT_FATAL_DEATH) {
            renderFatalDeathCinematic(g, font, sw, sh, state, easedSlide, alpha, aByte);
            return;
        }
        if (ev == HardcoreHudState.EVENT_NEW_DAY) {
            // Unified in CinematicAnimationsOverlay (pixel-art rising sun + dawn_chime.ogg, ZERO duplicate banner!)
            return;
        }

        String title;
        String subtitle;
        int accent;
        float barRatio = -1f;

        switch (ev) {
            case HardcoreHudState.EVENT_BLOOD_MOON -> {
                title = "LUNA DE SANGRE";
                subtitle = "No puedes dormir  •  La noche se intensifica";
                accent = CRIMSON;
            }
            case HardcoreHudState.EVENT_REVIVAL -> {
                String who = state.lastEventActor.isEmpty() ? "UN COMPAÑERO" : state.lastEventActor.toUpperCase();
                float maxSec = state.livesMode > 0 ? 60f : 45f;
                title = "COMPAÑERO HERIDO";
                subtitle = who + " necesita rescate  •  " + Math.max(1, state.eventSec) + "s restantes";
                accent = CRIMSON;
                barRatio = Mth.clamp(state.eventSec / maxSec, 0f, 1f);
            }
            case HardcoreHudState.EVENT_TOTEM -> {
                String who = state.lastEventActor.isEmpty() ? "Un jugador" : state.lastEventActor;
                title = "TOTEM DE INMORTALIDAD";
                subtitle = who + " esquivo la muerte por un segundo";
                accent = GOLD;
            }
            default -> {
                return;
            }
        }

        int w = Math.max(216, Math.max(font.width(title), font.width(subtitle)) + 44);
        int h = (barRatio >= 0f ? 42 : 36);
        int x = (sw - w) / 2;
        int targetY = 46; // Cleanly below Jade/BossBar so ZERO overlaps!
        int y = (int) (targetY - (1f - easedSlide) * 18f);

        if (ev == HardcoreHudState.EVENT_REVIVAL) {
            float pulse = 0.5f + 0.5f * Mth.sin(state.elapsedSeconds * 7.5f);
            int glowA = (int) (alpha * (35 + 45 * pulse));
            g.fill(x - 3, y - 3, x + w + 3, y + h + 3, withAlpha(CRIMSON, glowA));
        }

        drawObsidianPanelAlpha(g, x, y, w, h, accent, alpha);

        int cx = x + w / 2;
        int titleW = font.width(title);
        int ruleY = y + 11;
        int ruleColor = withAlpha(accent, (int) (alpha * 140));
        g.fill(x + 14, ruleY, cx - titleW / 2 - 8, ruleY + 1, ruleColor);
        g.fill(cx + titleW / 2 + 8, ruleY, x + w - 14, ruleY + 1, ruleColor);

        g.drawCenteredString(font, title, cx, y + 8, withAlpha(accent == GOLD ? GOLD : IVORY, aByte));
        g.drawCenteredString(font, subtitle, cx, y + 21, withAlpha(SLATE_TEXT, aByte));

        if (barRatio >= 0f) {
            int bx = x + 14;
            int by = y + h - 7;
            int bw = w - 28;
            g.fill(bx, by, bx + bw, by + 2, withAlpha(0x181C26, aByte));
            int fillW = Math.max(1, (int) (bw * barRatio));
            g.fill(bx, by, bx + fillW, by + 2, withAlpha(CRIMSON, aByte));
        }
    }

    /**
     * DEDsafio-inspired AAA "VIDA PERDIDA" Banner with Skin Portrait + Animated Shattering Heart Shards!
     */
    private static void renderLifeLostCinematic(GuiGraphics g, Font font, int sw, HardcoreHudState state,
                                                float easedSlide, float alpha, int aByte) {
        String who = state.lastEventActor.isEmpty() ? "Un jugador" : state.lastEventActor;
        int maxLives = Math.max(3, state.livesMode);
        int rem = Mth.clamp(state.lastLivesLeft, 0, maxLives - 1);

        String title = "VIDA PERDIDA";
        String sub = who + "  •  Quedan " + rem + "/" + maxLives + " vidas";

        int w = Math.max(240, font.width(sub) + 68);
        int h = 58;
        int x = (sw - w) / 2;
        int y = (int) (46 - (1f - easedSlide) * 20f); // Cleanly below Jade/BossBar!
        float age = state.bannerAge;

        // Subtle pulsing crimson aura behind frame
        float pulse = 0.5f + 0.5f * Mth.sin(state.elapsedSeconds * 8f);
        g.fill(x - 3, y - 3, x + w + 3, y + h + 3, withAlpha(CRIMSON, (int) (alpha * (32 + 44 * pulse))));

        drawObsidianPanelAlpha(g, x, y, w, h, CRIMSON, alpha);

        // Left 16x16 Real Skin Face Portrait in burnished crimson-gold frame
        PlayerSkin skin = state.getSkinForName(who);
        drawSkinPortrait(g, font, who, skin, true, x + 12, y + 18, 18, true);

        // Right content block
        int contentCx = x + 36 + (w - 44) / 2;
        int tw = font.width(title);
        g.fill(x + 42, y + 11, contentCx - tw / 2 - 6, y + 12, withAlpha(CRIMSON, (int) (alpha * 160)));
        g.fill(contentCx + tw / 2 + 6, y + 11, x + w - 12, y + 12, withAlpha(CRIMSON, (int) (alpha * 160)));
        g.drawCenteredString(font, title, contentCx, y + 8, withAlpha(CRIMSON_BRIGHT, aByte));

        // 3 Large 11x10 Pixel-Art Hearts — with real shatter animation on the lost heart (index == rem)!
        int totalHW = maxLives * 18 - 7;
        int hx0 = contentCx - totalHW / 2;
        int hy = y + 22;

        for (int i = 0; i < maxLives; i++) {
            int hx = hx0 + i * 18;
            if (i < rem) {
                // Intact glowing crimson heart
                drawLargeHeart11x10(g, hx, hy, true, false, alpha);
            } else if (i > rem) {
                // Previously lost hollowed heart
                drawLargeHeart11x10(g, hx, hy, false, false, alpha);
            } else {
                // THE JUST-LOST HEART: Shake -> Flash -> Explode into 14 pixel shards!
                if (age < 0.45f) {
                    int jx = (int) (Mth.sin(age * 78f) * 2.2f);
                    int jy = (int) (Mth.cos(age * 64f) * 1.2f);
                    drawLargeHeart11x10(g, hx + jx, hy + jy, true, false, alpha);
                    // Diagonal fracture crack across heart
                    g.fill(hx + jx + 5, hy + jy + 2, hx + jx + 6, hy + jy + 5, withAlpha(0x0B0D13, aByte));
                    g.fill(hx + jx + 4, hy + jy + 5, hx + jx + 5, hy + jy + 8, withAlpha(0x0B0D13, aByte));
                } else if (age < 0.62f) {
                    // White-hot impact flash
                    drawLargeHeart11x10(g, hx, hy, true, true, alpha);
                } else {
                    // Empty socket left behind
                    drawLargeHeart11x10(g, hx, hy, false, false, alpha * 0.85f);
                    // 14 animated pixel shards exploding outward with gravity!
                    float st = age - 0.62f;
                    if (st < 1.6f) {
                        float shardAlpha = alpha * Mth.clamp(1f - st / 1.55f, 0f, 1f);
                        int sa = (int) (shardAlpha * 255f);
                        for (int s = 0; s < 14; s++) {
                            float angle = (float) (s * (Math.PI * 2.0 / 14.0) + (s % 3) * 0.18);
                            float speed = 16f + (s % 4) * 9f;
                            float px = hx + 5f + Mth.cos(angle) * speed * st;
                            float py = hy + 4f + Mth.sin(angle) * speed * st + 26f * st * st;
                            int sz = (s % 3 == 0) ? 2 : 1;
                            int col = (s % 4 == 0) ? GOLD_BRIGHT : ((s % 2 == 0) ? CRIMSON_BRIGHT : CRIMSON);
                            g.fill((int) px, (int) py, (int) px + sz, (int) py + sz, withAlpha(col, sa));
                        }
                    }
                }
            }
        }

        g.drawCenteredString(font, sub, contentCx, y + 40, withAlpha(IVORY, aByte));
    }

    /**
     * DEDsafio-grade AAA "FIN DEL INTENTO" Fatal Death Banner:
     * Large fractured grayscale skin portrait + staggered 3-heart shatter cascade + impact micro-shake!
     */
    private static void renderFatalDeathCinematic(GuiGraphics g, Font font, int sw, int sh, HardcoreHudState state,
                                                  float easedSlide, float alpha, int aByte) {
        String who = state.lastEventActor.isEmpty() ? "EL EQUIPO" : state.lastEventActor;
        int maxLives = Math.max(3, state.livesMode);
        String title = "SIN VIDAS  •  " + who.toUpperCase();
        String sub = "Reiniciando mundo en " + Math.max(1, state.eventSec) + "s  •  Intento #" + state.attempt + " terminado";

        // Dramatic cinema letterbox bars
        int letterH = (int) (20 * easedSlide);
        int letterCol = withAlpha(0x050609, (int) (alpha * 228));
        g.fill(0, 0, sw, letterH, letterCol);
        g.fill(0, sh - letterH, sw, sh, letterCol);
        g.fill(0, letterH, sw, letterH + 1, withAlpha(CRIMSON, (int) (alpha * 165)));
        g.fill(0, sh - letterH - 1, sw, sh - letterH, withAlpha(CRIMSON, (int) (alpha * 165)));

        float age = state.bannerAge;
        // Subtle impact micro-shake right as each heart shatters (0.45s, 1.05s, 1.65s)!
        int shakeX = 0, shakeY = 0;
        for (float tHit : new float[]{0.45f, 1.05f, 1.65f}) {
            if (age >= tHit && age < tHit + 0.22f) {
                float u = 1f - (age - tHit) / 0.22f;
                shakeX += (int) (Mth.sin(age * 95f) * 3.0f * u);
                shakeY += (int) (Mth.cos(age * 82f) * 1.8f * u);
            }
        }

        int w = Math.max(264, Math.max(font.width(title), font.width(sub)) + 74);
        int h = 66;
        int x = (sw - w) / 2 + shakeX;
        int y = (int) (48 - (1f - easedSlide) * 18f) + shakeY;

        float pulse = 0.5f + 0.5f * Mth.sin(state.elapsedSeconds * 7.5f);
        g.fill(x - 4, y - 4, x + w + 4, y + h + 4, withAlpha(CRIMSON, (int) (alpha * (42 + 48 * pulse))));
        drawObsidianPanelAlpha(g, x, y, w, h, CRIMSON_BRIGHT, alpha);

        // Large 24x24 fallen player skin portrait darkened + jagged diagonal obsidian/crimson fracture crack!
        int px = x + 12;
        int py = y + 18;
        PlayerSkin skin = state.getSkinForName(who);
        drawSkinPortrait(g, font, who, skin, false, px, py, 24, false);
        // Desaturating dark shadow glaze + crimson tint over portrait
        g.fill(px, py, px + 24, py + 24, withAlpha(0x16060A, (int) (alpha * 125)));
        if (age > 0.35f) {
            float crackProg = Mth.clamp((age - 0.35f) / 0.55f, 0f, 1f);
            int steps = (int) (crackProg * 22);
            int crackDark = withAlpha(0x050508, aByte);
            int crackGlow = withAlpha(CRIMSON_BRIGHT, (int) (alpha * 200));
            for (int k = 0; k < steps; k++) {
                int cxp = px + 3 + k + ((k % 5 == 0) ? -1 : 0);
                int cyp = py + 2 + k + ((k % 4 == 0) ? 1 : 0);
                if (cxp < px + 23 && cyp < py + 23) {
                    g.fill(cxp, cyp, cxp + 2, cyp + 1, crackDark);
                    g.fill(cxp + 1, cyp + 1, cxp + 2, cyp + 2, crackGlow);
                }
            }
        }

        int contentCx = x + 44 + (w - 52) / 2;
        int tw = font.width(title);
        g.fill(x + 48, y + 11, contentCx - tw / 2 - 6, y + 12, withAlpha(CRIMSON, (int) (alpha * 170)));
        g.fill(contentCx + tw / 2 + 6, y + 11, x + w - 12, y + 12, withAlpha(CRIMSON, (int) (alpha * 170)));
        g.drawCenteredString(font, title, contentCx, y + 8, withAlpha(CRIMSON_BRIGHT, aByte));

        // 3 Large 11x10 Hearts shattering in staggered cascade (0.45s, 1.05s, 1.65s)!
        int totalHW = maxLives * 18 - 7;
        int hx0 = contentCx - totalHW / 2;
        int hy = y + 22;
        for (int i = 0; i < maxLives; i++) {
            int hx = hx0 + i * 18;
            float breakAt = 0.45f + i * 0.60f;
            if (age < breakAt - 0.14f) {
                drawLargeHeart11x10(g, hx, hy, true, false, alpha);
            } else if (age < breakAt) {
                int jx = (int) (Mth.sin(age * 88f) * 2f);
                drawLargeHeart11x10(g, hx + jx, hy, true, true, alpha);
            } else {
                drawLargeHeart11x10(g, hx, hy, false, false, alpha * 0.85f);
                float st = age - breakAt;
                if (st < 1.8f) {
                    int sa = (int) (alpha * Mth.clamp(1f - st / 1.75f, 0f, 1f) * 255f);
                    for (int s = 0; s < 12; s++) {
                        float ang = (float) (s * (Math.PI * 2.0 / 12.0) + i * 0.4);
                        float spd = 15f + (s % 4) * 8f;
                        float sx = hx + 5f + Mth.cos(ang) * spd * st;
                        float sy = hy + 4f + Mth.sin(ang) * spd * st + 24f * st * st;
                        g.fill((int) sx, (int) sy, (int) sx + 2, (int) sy + 2, withAlpha(s % 3 == 0 ? GOLD_BRIGHT : CRIMSON_BRIGHT, sa));
                    }
                }
            }
        }

        g.drawCenteredString(font, sub, contentCx, y + 39, withAlpha(IVORY, aByte));

        // 6s Countdown Bar
        float barRatio = Mth.clamp(state.eventSec / 6f, 0f, 1f);
        int bx = x + 46;
        int by = y + h - 8;
        int bw = w - 58;
        g.fill(bx, by, bx + bw, by + 3, withAlpha(0x181C26, aByte));
        g.fill(bx, by, bx + Math.max(2, (int) (bw * barRatio)), by + 3, withAlpha(CRIMSON_BRIGHT, aByte));
    }

    /**
     * AAA Celestial "RESUCITADO" Angelic Revival Banner with Unfolding Pixel-Art Wings + Halo + Golden Motes!
     */
    private static void renderAngelReviveCinematic(GuiGraphics g, Font font, int sw, HardcoreHudState state,
                                                   float easedSlide, float alpha, int aByte) {
        String revived = state.lastEventActor.isEmpty() ? "Un compañero" : state.lastEventActor;
        String savior = state.lastSaviorName;
        String title = "RESUCITADO";
        String sub = !savior.isEmpty()
                ? (savior + " trajo de vuelta a " + revived)
                : ("Luz angelical trajo de vuelta a " + revived);

        int w = Math.max(256, font.width(sub) + 68);
        int h = 46;
        int x = (sw - w) / 2;
        int y = (int) (54 - (1f - easedSlide) * 18f); // Cleanly below Jade/BossBar + room for wings & halo!
        int cx = x + w / 2;
        float age = state.bannerAge;

        // Soft radiant golden-ivory aura around banner
        float breathe = 0.65f + 0.35f * Mth.sin(state.elapsedSeconds * 4.5f);
        g.fill(x - 4, y - 4, x + w + 4, y + h + 4, withAlpha(GOLD_BRIGHT, (int) (alpha * 42 * breathe)));
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, withAlpha(CELESTIAL, (int) (alpha * 55 * breathe)));

        // Hand-crafted 2x Pixel-Art Angelic Wing Crest + Floating Halo unfolding cleanly above top border!
        float unfold = easeOutBack(Mth.clamp(age / 0.75f, 0f, 1f));
        drawAngelicWingsAndHalo(g, cx, y - 10, unfold, alpha, state.elapsedSeconds);

        // Rising golden celestial motes around the crest
        for (int i = 0; i < 16; i++) {
            float seed = i * 2.17f;
            float mx = cx + Mth.sin(seed * 3.1f + state.elapsedSeconds * 1.1f) * (w * 0.44f);
            float my = (y + h) - (((state.elapsedSeconds * (14f + (i % 4) * 5f) + i * 19f) % (h + 26)));
            float flick = 0.45f + 0.55f * Mth.sin(state.elapsedSeconds * 5f + seed);
            int ma = (int) (alpha * flick * 185f);
            int sz = (i % 3 == 0) ? 2 : 1;
            g.fill((int) mx, (int) my, (int) mx + sz, (int) my + sz, withAlpha(i % 2 == 0 ? CELESTIAL : GOLD_BRIGHT, ma));
        }

        // Gilded Obsidian-Gold Banner Frame
        drawObsidianPanelAlpha(g, x, y, w, h, GOLD_BRIGHT, alpha);
        // Extra inner ivory-gold top shimmer
        g.fill(x + 2, y + 2, x + w - 2, y + 3, withAlpha(CELESTIAL, (int) (alpha * 110)));

        // Left 16x16 Revived Player Skin Portrait framed in radiant gold
        PlayerSkin skin = state.getSkinForName(revived);
        drawSkinPortrait(g, font, revived, skin, true, x + 12, y + 13, 18, true);

        int contentCx = x + 36 + (w - 44) / 2;
        int tw = font.width(title);
        g.fill(x + 42, y + 13, contentCx - tw / 2 - 7, y + 14, withAlpha(GOLD_BRIGHT, (int) (alpha * 180)));
        g.fill(contentCx + tw / 2 + 7, y + 13, x + w - 12, y + 14, withAlpha(GOLD_BRIGHT, (int) (alpha * 180)));
        g.drawCenteredString(font, title, contentCx, y + 10, withAlpha(CELESTIAL, aByte));
        g.drawCenteredString(font, sub, contentCx, y + 26, withAlpha(GOLD, aByte));
    }

    // =========================================================================
    // COMPONENT 3: FULL-SCREEN ZERO-VOID CINEMATIC WORLD LOADING OVERLAY
    // =========================================================================
    private static void renderLoadingOverlay(GuiGraphics g, Font font, int sw, int sh, HardcoreHudState state) {
        float alpha = easeInOutCubic(state.loadingAlpha);
        int bgA = (int) (alpha * 250f);
        int textA = (int) (alpha * 255f);
        if (textA < 5) return;

        g.fillGradient(0, 0, sw, sh, withAlpha(0x06070B, bgA), withAlpha(0x0F1119, bgA));

        int cy = sh / 2;
        int glowH = 95;
        g.fillGradient(0, cy - glowH, sw, cy, withAlpha(0x1E090D, 0), withAlpha(0x280B10, (int) (alpha * 105)));
        g.fillGradient(0, cy, sw, cy + glowH, withAlpha(0x280B10, (int) (alpha * 105)), withAlpha(0x1E090D, 0));

        float t = state.elapsedSeconds;
        for (int i = 0; i < 28; i++) {
            float seed = i * 1.6180339f;
            float px = ((seed * 371.7f + Mth.sin(t * 0.4f + seed) * 18f) % sw + sw) % sw;
            float speed = 12f + (i % 5) * 5.5f;
            float py = sh - (((t * speed + i * 47.3f) % (sh + 24)));
            int size = (i % 4 == 0) ? 2 : 1;
            int moteCol = (i % 3 == 0) ? GOLD : CRIMSON;
            float flicker = 0.45f + 0.55f * Mth.sin(t * 2.5f + seed * 3f);
            int ma = (int) (alpha * flicker * 145f);
            g.fill((int) px, (int) py, (int) px + size, (int) py + size, withAlpha(moteCol, ma));
        }

        int trimA = (int) (alpha * 90f);
        g.fill(24, 18, sw - 24, 19, withAlpha(GOLD_MUTED, trimA));
        g.fill(24, sh - 19, sw - 24, sh - 18, withAlpha(GOLD_MUTED, trimA));

        int cx = sw / 2;

        drawPixelDiamond(g, cx, cy - 54, 7, withAlpha(CRIMSON, textA));
        drawPixelDiamond(g, cx, cy - 54, 4, withAlpha(0x0B0D13, textA));
        drawPixelDiamond(g, cx, cy - 54, 2, withAlpha(GOLD, textA));

        g.drawCenteredString(font, "PHOBIA HARDCORE", cx, cy - 36, withAlpha(IVORY, textA));

        String attemptLine = "INTENTO  #" + state.attempt;
        int attW = font.width(attemptLine);
        g.fill(cx - 110, cy - 19, cx - attW / 2 - 10, cy - 18, withAlpha(GOLD_MUTED, (int) (alpha * 160)));
        g.fill(cx + attW / 2 + 10, cy - 19, cx + 110, cy - 18, withAlpha(GOLD_MUTED, (int) (alpha * 160)));
        g.drawCenteredString(font, attemptLine, cx, cy - 23, withAlpha(GOLD, textA));

        int barW = 224;
        int barH = 5;
        int bx = cx - barW / 2;
        int by = cy + 2;

        g.fill(bx - 1, by - 1, bx + barW + 1, by + barH + 1, withAlpha(0x282F40, textA));
        g.fill(bx, by, bx + barW, by + barH, withAlpha(0x090B10, textA));

        float pct = Mth.clamp(state.smoothLoadPct, 0.04f, 1f);
        int fillW = Math.max(2, (int) (barW * pct));
        g.fillGradient(bx, by, bx + fillW, by + barH, withAlpha(CRIMSON, textA), withAlpha(0xFF8C1D24, textA));
        g.fill(bx, by, bx + fillW, by + 1, withAlpha(GOLD, (int) (alpha * 190)));

        int gleamPos = (int) (((t * 140f) % (barW + 40)) - 20);
        int gx1 = Math.max(bx, bx + gleamPos);
        int gx2 = Math.min(bx + fillW, bx + gleamPos + 22);
        if (gx2 > gx1) {
            g.fill(gx1, by, gx2, by + barH, withAlpha(0xFFFFFF, (int) (alpha * 95)));
        }

        String phase;
        if (pct < 0.30f) {
            phase = "Generando nueva semilla y biomas...";
        } else if (pct < 0.68f) {
            phase = "Sincronizando terreno y estructuras...";
        } else if (pct < 0.94f) {
            phase = "Preparando spawn seguro y reuniendo al equipo...";
        } else {
            phase = "Terreno listo  •  60s de inmortalidad al moverte";
        }
        g.drawCenteredString(font, phase, cx, cy + 16, withAlpha(SLATE_TEXT, textA));

        String pctStr = ((int) Math.round(pct * 100f)) + "%";
        g.drawCenteredString(font, pctStr, cx, cy + 29, withAlpha(GOLD, (int) (alpha * 210)));

        if (!state.lastSeedText.isEmpty()) {
            String seedFooter = "SEMILLA  " + state.lastSeedText;
            g.drawCenteredString(font, seedFooter, cx, sh - 34, withAlpha(SLATE_DIM, (int) (alpha * 190)));
        }
    }

    private static void renderDownedCrawlHud(GuiGraphics g, Minecraft mc, Font font, int sw, int sh, float t) {
        int maxTicks = Math.max(20, HardcoreRevivalConfig.getActive().secondsUntilDeath * 20);
        int passed = PlayerHardcoreRevivalManager.getKnockoutTicksPassed(mc.player);
        int remTicks = Math.max(0, maxTicks - passed);
        int remSec = (int) Math.ceil(remTicks / 20.0);
        float remRatio = Mth.clamp(remTicks / (float) maxTicks, 0f, 1f);
        boolean beingRescued = HardcoreRevivalClient.isBeingRescued();

        // Pulsing crimson (or warm golden when being rescued) heartbeat edge vignette
        float pulse = 0.55f + 0.45f * Mth.sin(t * (beingRescued ? 4.5f : 6.5f));
        int vigRgb = beingRescued ? 0xE3B353 : 0x8C0C16;
        int vigA = (int) ((beingRescued ? 55f : 82f) * pulse);
        g.fillGradient(0, 0, sw, 36, withAlpha(vigRgb, vigA), withAlpha(vigRgb, 0));
        g.fillGradient(0, sh - 44, sw, sh, withAlpha(vigRgb, 0), withAlpha(vigRgb, vigA));

        String title = beingRescued
                ? "TE ESTÁN REVIVIENDO  •  NO TE MUEVAS"
                : "DERRIBADO  •  ARRÁSTRATE A CUBIERTO (WASD)";
        String sub = beingRescued
                ? "Rescate angelical en curso...  (" + remSec + "s)"
                : remSec + "s restantes  •  Mantén [ESPACIO] 3s (o /rendirse) para rendirte";

        int w = Math.max(256, Math.max(font.width(title), font.width(sub)) + 30);
        int h = 44;
        int x = (sw - w) / 2;
        int y = sh - 92; // Cleanly above hotbar + health/armor bars

        int accent = beingRescued ? GOLD_BRIGHT : CRIMSON_BRIGHT;
        drawObsidianPanelAlpha(g, x, y, w, h, accent, 0.92f);

        int cx = x + w / 2;
        g.drawCenteredString(font, title, cx, y + 7, beingRescued ? CELESTIAL : CRIMSON_BRIGHT);

        // Bleed-out timer bar
        int bx = x + 12;
        int by = y + 20;
        int bw = w - 24;
        g.fill(bx, by, bx + bw, by + 4, 0xCC0A0C12);
        drawBorder1px(g, bx - 1, by - 1, bw + 2, 6, 0xFF2B3142);
        int fillW = Math.max(1, (int) (bw * remRatio));
        g.fillGradient(bx, by, bx + fillW, by + 4,
                beingRescued ? GOLD_BRIGHT : CRIMSON_BRIGHT,
                beingRescued ? GOLD_MUTED : CRIMSON_DARK);

        // If holding [SPACE] to accept fate, draw live hold-progress fill across bottom strip!
        if (!beingRescued && HardcoreChileHudClient.giveUpHoldTicks > 0) {
            float holdRatio = Mth.clamp(HardcoreChileHudClient.giveUpHoldTicks / (float) HardcoreChileHudClient.GIVE_UP_HOLD_TICKS, 0f, 1f);
            int hw = Math.max(2, (int) (bw * holdRatio));
            g.fill(bx, y + 36, bx + bw, y + 39, 0xAA161A24);
            g.fill(bx, y + 36, bx + hw, y + 39, GOLD_BRIGHT);
            int pct = (int) Math.round(holdRatio * 100f);
            g.drawCenteredString(font, "Rindiendose... " + pct + "%  (suelta [ESPACIO] para cancelar)", cx, y + 27, GOLD_BRIGHT);
        } else {
            g.drawCenteredString(font, sub, cx, y + 29, beingRescued ? GOLD : SLATE_TEXT);
        }
    }

    private static void renderZoomPill(GuiGraphics g, Font font, int sw, int sh) {
        double div = HardcoreZoomController.INSTANCE.getCurrentDivisor();
        String label = String.format(java.util.Locale.ROOT, "ZOOM  %.1fx", div);
        int w = font.width(label) + 18;
        int h = 15;
        int x = (sw - w) / 2;
        int y = sh - 58;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xCC050609);
        g.fillGradient(x, y, x + w, y + h, 0xC80B0D13, 0xBA131722);
        drawBorder1px(g, x, y, w, h, GOLD_MUTED);
        g.fill(x, y, x + w, y + 1, GOLD);
        g.drawCenteredString(font, label, x + w / 2, y + 4, IVORY);
    }

    private static void renderEdgeBloom(GuiGraphics g, int sw, int sh, int rgb, float strength, float t, int edge, float maxAlpha) {
        float pulse = 0.72f + 0.28f * Mth.sin(t * 1.8f);
        int maxA = (int) (strength * pulse * maxAlpha);
        if (maxA <= 1) return;
        g.fillGradient(0, 0, sw, edge, withAlpha(rgb, maxA), withAlpha(rgb, 0));
        g.fillGradient(0, sh - edge, sw, sh, withAlpha(rgb, 0), withAlpha(rgb, maxA));
    }

    private static void renderAngelScreenBloom(GuiGraphics g, int sw, int sh, float strength, float t) {
        float breathe = 0.70f + 0.30f * Mth.sin(t * 3.0f);
        int topA = (int) (strength * breathe * 78f);
        int botA = (int) (strength * breathe * 46f);
        if (topA <= 1) return;
        // Soft celestial light descending from top + gentle warm floor glow
        g.fillGradient(0, 0, sw, 68, withAlpha(0xFFE9A8, topA), withAlpha(0xFFE9A8, 0));
        g.fillGradient(0, sh - 40, sw, sh, withAlpha(0xFFE9A8, 0), withAlpha(0xFFE9A8, botA));
    }

    // =========================================================================
    // PIXEL-ART SPRITE RENDERERS (HEARTS, WINGS, HALO, OBSIDIAN FRAMES)
    // =========================================================================
    private static void drawMiniHeart7x6(GuiGraphics g, int x, int y, boolean alive, boolean pulseBright) {
        int fillCol = alive ? (pulseBright ? CRIMSON_BRIGHT : CRIMSON) : 0xFF1A1F2B;
        int hiCol   = alive ? 0xFFFF9CA3 : 0xFF2B3242;
        for (int row = 0; row < 6; row++) {
            for (int col = 0; col < 7; col++) {
                int v = HEART_7X6[row][col];
                if (v == 0) continue;
                int c = (v == 3) ? hiCol : fillCol;
                g.fill(x + col, y + row, x + col + 1, y + row + 1, c);
            }
        }
    }

    private static void drawLargeHeart11x10(GuiGraphics g, int x, int y, boolean filled, boolean whiteFlash, float alpha) {
        int aByte = Mth.clamp((int) (alpha * 255f), 0, 255);
        for (int r = 0; r < 10; r++) {
            for (int c = 0; c < 11; c++) {
                int v = HEART_11X10[r][c];
                if (v == 0) continue;
                int rgb;
                if (whiteFlash) {
                    rgb = (v == 1) ? GOLD_BRIGHT : 0xFFFFFF;
                } else if (filled) {
                    rgb = switch (v) {
                        case 1 -> 0x2A090D;
                        case 3 -> 0xFFFFB2B8;
                        case 4 -> 0xA31D25;
                        default -> CRIMSON_BRIGHT;
                    };
                } else {
                    rgb = (v == 1) ? 0x353D4F : 0x12151F;
                }
                g.fill(x + c, y + r, x + c + 1, y + r + 1, withAlpha(rgb, aByte));
            }
        }
    }

    private static void drawAngelicWingsAndHalo(GuiGraphics g, int cx, int cy, float unfold, float alpha, float t) {
        int aByte = Mth.clamp((int) (alpha * 255f), 0, 255);
        int spread = (int) (unfold * 4f);
        int pxScale = 2;

        // Mirrored 2x crisp pixel-art feathered wings unfolding smoothly from central crest (56px wingspan!)
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 12; c++) {
                int v = WING_HALF[r][c];
                if (v == 0) continue;
                int rgb = (v == 1) ? GOLD : ((v == 3) ? 0xFFFFFF : CELESTIAL);
                int col = withAlpha(rgb, aByte);
                int dx = ((11 - c) * pxScale) + 4 + spread;
                int py = cy - 7 + r * pxScale;
                // Left wing (mirrored)
                g.fill(cx - dx - pxScale, py, cx - dx, py + pxScale, col);
                // Right wing
                g.fill(cx + dx, py, cx + dx + pxScale, py + pxScale, col);
            }
        }

        // Floating Golden Halo ring hovering smoothly above wings
        int bob = (int) Math.round(Mth.sin(t * 4.2f) * 1.4f);
        int hy = cy - 13 + bob;
        int haloCol = withAlpha(GOLD_BRIGHT, aByte);
        int haloHi  = withAlpha(0xFFFFFF, (int) (alpha * 230f));
        g.fill(cx - 8, hy, cx + 8, hy + 2, haloCol);
        g.fill(cx - 11, hy + 1, cx - 8, hy + 3, haloCol);
        g.fill(cx + 8, hy + 1, cx + 11, hy + 3, haloCol);
        g.fill(cx - 8, hy + 3, cx + 8, hy + 4, haloCol);
        g.fill(cx - 5, hy, cx + 5, hy + 1, haloHi);

        // Radiant golden core diamond anchoring the wings
        drawPixelDiamond(g, cx, cy + 1, 4, withAlpha(GOLD_BRIGHT, aByte));
        drawPixelDiamond(g, cx, cy + 1, 2, withAlpha(0xFFFFFF, aByte));
    }

    private static void drawObsidianPanelAlpha(GuiGraphics g, int x, int y, int w, int h, int accentColor, float alpha) {
        int shadowA = (int) (alpha * 0x66);
        int topA = (int) (alpha * 0xDC);
        int botA = (int) (alpha * 0xCE);
        int outerA = (int) (alpha * 0xEE);
        int innerA = (int) (alpha * 0xFF);
        int accA = (int) (alpha * 0xFF);

        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, withAlpha(0x000000, shadowA));
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, withAlpha(BORDER_OUTER, outerA));
        g.fillGradient(x, y, x + w, y + h, withAlpha(BG_TOP, topA), withAlpha(BG_BOTTOM, botA));
        drawBorder1px(g, x, y, w, h, withAlpha(BORDER_INNER, innerA));
        g.fill(x + 1, y + 1, x + w - 1, y + 2, withAlpha(HIGHLIGHT_TOP, (int) (alpha * 0x26)));
        g.fill(x, y, x + w, y + 2, withAlpha(accentColor, accA));

        int brk = withAlpha(GOLD, (int) (alpha * 200));
        int len = 4;
        g.fill(x, y, x + len, y + 1, brk);
        g.fill(x, y, x + 1, y + len, brk);
        g.fill(x + w - len, y, x + w, y + 1, brk);
        g.fill(x + w - 1, y, x + w, y + len, brk);
        g.fill(x, y + h - 1, x + len, y + h, brk);
        g.fill(x, y + h - len, x + 1, y + h, brk);
        g.fill(x + w - len, y + h - 1, x + w, y + h, brk);
        g.fill(x + w - 1, y + h - len, x + w, y + h, brk);
    }

    private static void drawBorder1px(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static void drawPixelDiamond(GuiGraphics g, int cx, int cy, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int span = radius - Math.abs(dy);
            g.fill(cx - span, cy + dy, cx + span + 1, cy + dy + 1, color);
        }
    }

    private static int withAlpha(int rgbOrArgb, int alpha) {
        int a = Mth.clamp(alpha, 0, 255);
        return (a << 24) | (rgbOrArgb & 0x00FFFFFF);
    }

    private static float easeOutCubic(float x) {
        float t = Mth.clamp(x, 0f, 1f);
        float inv = 1f - t;
        return 1f - inv * inv * inv;
    }

    private static float easeInOutCubic(float x) {
        float t = Mth.clamp(x, 0f, 1f);
        return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
    }

    private static float easeOutBack(float x) {
        float t = Mth.clamp(x, 0f, 1f);
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        return 1f + c3 * (float) Math.pow(t - 1f, 3) + c1 * (float) Math.pow(t - 1f, 2);
    }
}
