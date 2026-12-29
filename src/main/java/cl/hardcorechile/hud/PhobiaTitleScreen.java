package cl.hardcorechile.hud;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.CubeMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.PanoramaRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PHOBIA HARDCORE (V14) — Bespoke AAA Streamer-Series Title Screen.
 * - Replaces vanilla/Aquamirae TitleScreen cleanly (zero Realms clutter, zero Aquamirae logo hijack)
 * - Rotating 360° dark blood-moon twilight panorama + rising crimson/gold embers
 * - Hand-crafted 512x160 pixel-art carved metallic logo with subtle golden sheen sweep
 * - Hero "ENTRAR AL SERVIDOR" button with async non-blocking live server status ping
 * - 100% crash-proof Live 3D Player Model pedestal (breathes & tracks mouse cursor in real 3D!)
 */
public class PhobiaTitleScreen extends Screen {

    private static final ResourceLocation LOGO_TEX =
            ResourceLocation.fromNamespaceAndPath("hardcorechilehud", "textures/gui/phobia_hardcore_logo.png");
    private static final CubeMap PHOBIA_CUBEMAP =
            new CubeMap(ResourceLocation.fromNamespaceAndPath("hardcorechilehud", "textures/gui/title/background/panorama"));
    private static final PanoramaRenderer PHOBIA_PANORAMA = new PanoramaRenderer(PHOBIA_CUBEMAP);

    private static final String[] DARK_SPLASHES = {
            "3 vidas. 0 piedad.",
            "No te des vuelta en las cuevas...",
            "Algo gigante nada debajo tuyo.",
            "El Creeper ya te vio.",
            "Si caes, arrástrate hacia tus amigos.",
            "No mires a los ojos al Ángel.",
            "Las sombras despiertan en el Día 2.",
            "Cada noche puede ser la última.",
            "Escuchas pasos... pero estás solo.",
            "Sobrevive el miedo.",
            "Tu tumba guarda tu equipo, no tu vida.",
            "Cuidado con las esquinas oscuras.",
            "La Horda despierta al anochecer.",
            "No todo lo que brilla en el abismo es oro.",
            "Intento tras intento, hasta vencer."
    };

    // Obsidian & Burnished Gold Palette (unified across entire Phobia Hardcore UI)
    private static final int CRIMSON        = 0xFFD1343C;
    private static final int CRIMSON_BRIGHT = 0xFFFF4D58;
    private static final int GOLD           = 0xFFE3B353;
    private static final int GOLD_BRIGHT    = 0xFFFFE599;
    private static final int IVORY          = 0xFFF3EFE6;
    private static final int SLATE          = 0xFF9AA3B5;
    private static final int SLATE_DIM      = 0xFF646E82;
    private static final int ONLINE_GREEN   = 0xFF3CD47A;

    private final String splashText;
    private long openNanos = System.nanoTime();

    // Dynamic server quick-join & async ping state
    private ServerData primaryServer = null;
    private volatile int pingState = 0; // 0=checking, 1=online, -1=offline
    private volatile int pingOnline = 0;
    private volatile int pingMax = 0;
    private volatile long pingMs = 0;
    private boolean pingStarted = false;

    // 100% Null-Safe 3D Live Player Preview state
    private volatile PlayerSkin resolvedSkin = null;
    private PlayerModel<AbstractClientPlayer> classicModel = null;
    private PlayerModel<AbstractClientPlayer> slimModel = null;
    private int modCount = 0;

    public PhobiaTitleScreen() {
        super(Component.literal("Phobia Hardcore"));
        int idx = (int) (Math.abs(System.currentTimeMillis() / 1000L) % DARK_SPLASHES.length);
        this.splashText = DARK_SPLASHES[idx];
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    protected void init() {
        this.openNanos = System.nanoTime();
        this.modCount = (int) FabricLoader.getInstance().getAllMods().stream()
                .filter(m -> m.getContainingMod().isEmpty())
                .filter(m -> {
                    String id = m.getMetadata().getId();
                    return !id.equals("minecraft") && !id.equals("java") && !id.equals("fabricloader");
                })
                .count();

        // Load primary server from servers.dat cleanly
        if (this.minecraft != null) {
            try {
                ServerList list = new ServerList(this.minecraft);
                list.load();
                if (list.size() > 0) {
                    this.primaryServer = list.get(0);
                }
            } catch (Exception ignored) {
                this.primaryServer = null;
            }

            // Initialize 3D player models safely (never NPEs!)
            try {
                this.classicModel = new PlayerModel<>(this.minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
                this.slimModel = new PlayerModel<>(this.minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
            } catch (Exception ignored) {
                this.classicModel = null;
                this.slimModel = null;
            }

            // Resolve REAL active player skin (from in-game cache or Mojang Session Server!) with guaranteed fallback
            UUID uid = this.minecraft.getUser().getProfileId();
            if (uid == null) uid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + this.minecraft.getUser().getName()).getBytes(StandardCharsets.UTF_8));
            if (this.resolvedSkin == null) {
                this.resolvedSkin = DefaultPlayerSkin.get(uid);
            }
            MenuSkinCache.resolveAsync(this.minecraft, realSkin -> {
                if (realSkin != null && realSkin.texture() != null) {
                    this.resolvedSkin = realSkin;
                }
            });

            // Start lightweight async server status ping ONCE per screen open
            if (this.primaryServer != null && !this.pingStarted) {
                this.pingStarted = true;
                startAsyncServerPing(this.primaryServer.ip);
            }
        }

        // Responsive Left-Aligned Studio Menu Column!
        int colW = Math.min(220, Math.max(186, this.width / 3));
        int leftX = this.width >= 430 ? Math.max(24, (int) (this.width * 0.065f)) : (this.width - colW) / 2;
        int logoH = (int) (colW * (160f / 512f));
        int btnY0 = Math.max(24 + logoH + 22, (this.height - 134) / 2 + 12);
        int halfW = (colW - 6) / 2;

        // 1. Hero Button: Direct Server Connect (or Multiplayer if public/empty servers.dat)
        String heroLabel = (this.primaryServer != null) ? "▶  ENTRAR AL SERVIDOR" : "▶  JUGAR MULTIJUGADOR";
        this.addRenderableWidget(new PhobiaButton(leftX, btnY0, colW, 26, Component.literal(heroLabel), GOLD, true, btn -> {
            if (this.minecraft == null) return;
            if (this.primaryServer != null) {
                ConnectScreen.startConnecting(this, this.minecraft, ServerAddress.parseString(this.primaryServer.ip), this.primaryServer, false, null);
            } else {
                this.minecraft.setScreen(new JoinMultiplayerScreen(this));
            }
        }));

        // 2. Singleplayer | Multiplayer
        int y2 = btnY0 + 32;
        this.addRenderableWidget(new PhobiaButton(leftX, y2, halfW, 22, Component.literal("Un Jugador"), GOLD, false, btn -> {
            if (this.minecraft != null) this.minecraft.setScreen(new SelectWorldScreen(this));
        }));
        this.addRenderableWidget(new PhobiaButton(leftX + halfW + 6, y2, halfW, 22, Component.literal("Multijugador"), GOLD, false, btn -> {
            if (this.minecraft != null) this.minecraft.setScreen(new JoinMultiplayerScreen(this));
        }));

        // 3. Options | Mods (ModMenu)
        int y3 = y2 + 27;
        this.addRenderableWidget(new PhobiaButton(leftX, y3, halfW, 22, Component.literal("Opciones"), GOLD, false, btn -> {
            if (this.minecraft != null) this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options));
        }));
        this.addRenderableWidget(new PhobiaButton(leftX + halfW + 6, y3, halfW, 22, Component.literal("Mods"), GOLD, false, btn -> {
            openModsScreen();
        }));

        // 4. Language | Quit
        int y4 = y3 + 27;
        this.addRenderableWidget(new PhobiaButton(leftX, y4, halfW, 22, Component.literal("Idioma"), SLATE, false, btn -> {
            if (this.minecraft != null) this.minecraft.setScreen(new LanguageSelectScreen(this, this.minecraft.options, this.minecraft.getLanguageManager()));
        }));
        this.addRenderableWidget(new PhobiaButton(leftX + halfW + 6, y4, halfW, 22, Component.literal("Salir"), CRIMSON_BRIGHT, false, btn -> {
            if (this.minecraft != null) this.minecraft.stop();
        }));
    }

    private void openModsScreen() {
        if (this.minecraft == null) return;
        try {
            Class<?> cls = Class.forName("com.terraformersmc.modmenu.gui.ModsScreen");
            Screen modsScreen = (Screen) cls.getConstructor(Screen.class).newInstance(this);
            this.minecraft.setScreen(modsScreen);
            return;
        } catch (Throwable ignored) {}
        this.minecraft.setScreen(new PackSelectionScreen(
                this.minecraft.getResourcePackRepository(),
                r -> this.minecraft.options.updateResourcePacks(r),
                this.minecraft.getResourcePackDirectory(),
                Component.translatable("resourcePack.title")));
    }

    private static final long GLOBAL_CLOCK_START = System.nanoTime();

    /** Shared 360° dark Blood-Moon panorama + subtle rising embers for ALL menu screens (beats Aquamirae & Whimscape!). */
    public static void renderGlobalPanorama(GuiGraphics g, int w, int h, float partialTick) {
        PHOBIA_PANORAMA.render(g, w, h, 1.0f, partialTick);
        float t = (System.nanoTime() - GLOBAL_CLOCK_START) / 1_000_000_000f;
        g.fillGradient(0, 0, w, 46, 0xCC06070B, 0x0006070B);
        g.fillGradient(0, h - 52, w, h, 0x0006070B, 0xDC06070B);
        for (int i = 0; i < 24; i++) {
            float seed = i * 1.6180339f;
            float x = ((seed * 419.3f + Mth.sin(t * (0.4f + (i % 3) * 0.2f) + seed * 3f) * 20f) % w + w) % w;
            float speed = 9f + (i % 5) * 4.6f;
            float y = h - (((t * speed + i * 37.3f) % (h + 24)));
            float flick = 0.3f + 0.7f * Mth.sin(t * (2.2f + (i % 4)) + seed * 5f);
            int a = Mth.clamp((int) (flick * 125f), 10, 145);
            int sz = (i % 5 == 0) ? 2 : 1;
            int rgb = (i % 4 == 0) ? 0xFFE599 : ((i % 2 == 0) ? 0xFF4D58 : 0xB8323B);
            g.fill((int) x, (int) y, (int) x + sz, (int) y + sz, (a << 24) | rgb);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Rendered seamlessly inside render() with our custom 360° Blood-Moon Panorama!
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float t = (System.nanoTime() - openNanos) / 1_000_000_000f;

        // 1. Custom Rotating 360° Dark Blood-Moon Abyssal Panorama
        PHOBIA_PANORAMA.render(g, this.width, this.height, 1.0f, partialTick);

        // 2. Atmospheric Studio Vignette (dark left panel readability + bottom shadow + crimson horizon mist)
        int leftShadowW = Math.min(this.width, Math.max(260, (int) (this.width * 0.48f)));
        g.fillGradient(0, 0, this.width, 46, 0xCC06070B, 0x0006070B);
        g.fillGradient(0, this.height - 52, this.width, this.height, 0x0006070B, 0xDF06070B);
        // Subtle vertical dark veil behind left menu column
        for (int i = 0; i < 6; i++) {
            int x1 = (leftShadowW * i) / 6;
            int x2 = (leftShadowW * (i + 1)) / 6;
            int a = (int) ((1f - i / 6.0f) * 145f);
            g.fill(x1, 0, x2, this.height, (a << 24) | 0x07080D);
        }

        // 3. 42 Floating Embers & Obsidian Ash Motes drifting upward across the entire screen
        renderFloatingEmbers(g, t);

        // 4. Studio Carved Pixel-Art Logo (PHOBIA HARDCORE) + subtle golden sheen sweep + Spanish dark splash!
        int colW = Math.min(220, Math.max(186, this.width / 3));
        int leftX = this.width >= 430 ? Math.max(24, (int) (this.width * 0.065f)) : (this.width - colW) / 2;
        int logoW = colW;
        int logoH = (int) (logoW * (160f / 512f));
        int btnY0 = Math.max(24 + logoH + 22, (this.height - 134) / 2 + 12);
        int logoY = Math.max(14, btnY0 - logoH - 22);

        RenderSystem.enableBlend();
        g.blit(LOGO_TEX, leftX, logoY, logoW, logoH, 0f, 0f, 512, 160, 512, 160);
        RenderSystem.disableBlend();

        // Subtle periodic diagonal glint bar across logo every 6.5s
        float sheenCycle = t % 6.5f;
        if (sheenCycle < 0.75f) {
            float prog = sheenCycle / 0.75f;
            int sx = leftX + (int) (prog * (logoW - 18));
            g.fill(sx, logoY + (int) (logoH * 0.32f), sx + 14, logoY + (int) (logoH * 0.74f), 0x1AFFE8A8);
        }

        // Pulsing custom dark Spanish splash subtitle
        float spPulse = 0.78f + 0.22f * Mth.sin(t * 2.4f);
        int spAlpha = Mth.clamp((int) (spPulse * 235f), 80, 240);
        g.drawCenteredString(this.font, this.splashText, leftX + colW / 2, logoY + logoH + 4, (spAlpha << 24) | 0xE3B353);

        // 5. Render Server Live Status Strip right below Hero Button if primary server exists
        if (this.primaryServer != null) {
            int stripY = btnY0 + 119;
            renderServerStatusCard(g, leftX, stripY, colW, t);
        }

        // 6. Right Side: Live 3D Player Character Showcase Pedestal (tracks mouse smoothly in 3D!)
        if (this.width >= 430 && this.minecraft != null) {
            int rightAreaLeft = leftX + colW + 24;
            int pedCx = rightAreaLeft + (this.width - rightAreaLeft - 18) / 2;
            int pedCy = this.height / 2 + 14;
            render3DPlayerShowcase(g, pedCx, pedCy, mouseX, mouseY, t);
        }

        // 7. Render all interactive bespoke Obsidian-Gold buttons
        super.render(g, mouseX, mouseY, partialTick);

        // 8. Sleek Footer Bar (Version left, Mojang EULA notice right)
        int footY = this.height - 14;
        g.fill(14, footY - 5, this.width - 14, footY - 4, 0x33E3B353);
        g.drawString(this.font, "PHOBIA HARDCORE  v15.0", 16, footY, GOLD, true);
        int tagX = 16 + this.font.width("PHOBIA HARDCORE  v15.0") + 8;
        g.drawString(this.font, "•  Fabric 1.21.1  •  " + modCount + " mods", tagX, footY, SLATE_DIM, false);

        String copy = "Copyright Mojang AB. Do not distribute!";
        g.drawString(this.font, copy, this.width - this.font.width(copy) - 16, footY, 0xAA6A7385, false);
    }

    private void renderServerStatusCard(GuiGraphics g, int x, int y, int w, float t) {
        int h = 24;
        g.fill(x, y, x + w, y + h, 0xBB0A0C12);
        drawBorder(g, x, y, w, h, 0xFF232A3A);
        g.fill(x, y, x + 2, y + h, pingState == 1 ? ONLINE_GREEN : (pingState == -1 ? CRIMSON : GOLD));

        String srvName = this.primaryServer.name != null && !this.primaryServer.name.isEmpty()
                ? this.primaryServer.name : "Servidor Principal";
        srvName = this.font.plainSubstrByWidth(srvName, w - 16);
        g.drawString(this.font, srvName, x + 8, y + 3, IVORY, false);

        String status;
        int col;
        if (pingState == 1) {
            status = "● EN LÍNEA  •  " + pingOnline + "/" + pingMax + "  •  " + pingMs + "ms";
            col = ONLINE_GREEN;
        } else if (pingState == -1) {
            status = "○ SERVIDOR APAGADO (inicia el .bat)";
            col = SLATE_DIM;
        } else {
            int dots = ((int) (t * 3f)) % 3 + 1;
            status = "◌ Comprobando servidor" + ".".repeat(dots);
            col = GOLD;
        }
        g.drawString(this.font, this.font.plainSubstrByWidth(status, w - 16), x + 8, y + 13, col, false);
    }

    private void render3DPlayerShowcase(GuiGraphics g, int cx, int cy, int mouseX, int mouseY, float t) {
        // Sleek layered pedestal floor glow (no harsh vertical rectangle edge!)
        int pedW = 128;
        int pedY = cy + 54;
        g.fill(cx - pedW / 2 - 14, pedY - 3, cx + pedW / 2 + 14, pedY + 5, 0x4406070B);
        g.fill(cx - pedW / 2, pedY - 1, cx + pedW / 2, pedY + 2, 0x77D1343C);
        g.fill(cx - pedW / 2 + 18, pedY, cx + pedW / 2 - 18, pedY + 1, 0xCCE3B353);

        // Render live 3D Minecraft Player Model (grand heroic scale, mouse-tracking head & gentle breath!)
        PlayerSkin skin = this.resolvedSkin;
        if (skin != null && skin.texture() != null && (this.classicModel != null || this.slimModel != null)) {
            boolean slim = skin.model() == PlayerSkin.Model.SLIM;
            PlayerModel<AbstractClientPlayer> model = slim && this.slimModel != null ? this.slimModel : this.classicModel;
            if (model != null) {
                float relX = Mth.clamp((mouseX - cx) / 140f, -1.0f, 1.0f);
                float relY = Mth.clamp((mouseY - (cy - 36)) / 120f, -0.75f, 0.75f);

                // CRITICAL: EntityModel.young defaults to true in Minecraft 1.21.1! Force adult heroic proportions!
                model.young = false;
                model.riding = false;
                model.crouching = false;
                model.attackTime = 0f;

                model.head.setRotation(relY * 0.42f, relX * 0.55f, 0f);
                model.hat.copyFrom(model.head);
                model.body.setRotation(0f, 0f, 0f);
                model.jacket.copyFrom(model.body);

                float breath = Mth.sin(t * 2.1f);
                model.leftArm.setRotation(breath * 0.03f, 0f, -0.07f - breath * 0.025f);
                model.rightArm.setRotation(-breath * 0.03f, 0f, 0.07f + breath * 0.025f);
                model.leftSleeve.copyFrom(model.leftArm);
                model.rightSleeve.copyFrom(model.rightArm);

                model.leftLeg.setRotation(0.03f, 0f, -0.02f);
                model.rightLeg.setRotation(-0.03f, 0f, 0.02f);
                model.leftPants.copyFrom(model.leftLeg);
                model.rightPants.copyFrom(model.rightLeg);

                model.setAllVisible(true);

                // Properly scaled for adult 2.0-unit tall player (head to feet ~35% of screen height!)
                float scale = Math.min(64f, Math.max(44f, this.height * 0.168f));
                PoseStack pose = g.pose();
                pose.pushPose();
                pose.translate(cx, pedY - 3f + breath * 0.7f, 120f);
                pose.scale(scale, scale, scale);
                pose.mulPose(Axis.XP.rotationDegrees(-4f));
                pose.mulPose(Axis.YP.rotationDegrees(164f - relX * 16f));
                pose.translate(0f, -1.501f, 0f);

                Lighting.setupForEntityInInventory();
                MultiBufferSource.BufferSource buffers = this.minecraft.renderBuffers().bufferSource();
                RenderType rt = RenderType.entityTranslucent(skin.texture());
                model.renderToBuffer(pose, buffers.getBuffer(rt), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                buffers.endBatch();
                Lighting.setupFor3DItems();
                pose.popPose();
            }
        }

        // Sleek Obsidian Nameplate sized dynamically with generous padding so text NEVER clips!
        String playerName = this.minecraft.getUser().getName();
        String subTag = "SOBREVIVIENTE  •  3 VIDAS";
        int cardW = Math.max(138, Math.max(this.font.width(playerName), this.font.width(subTag)) + 28);
        int cardX = cx - cardW / 2;
        int cardY = pedY + 8;
        g.fill(cardX, cardY, cardX + cardW, cardY + 28, 0xD20A0C12);
        drawBorder(g, cardX, cardY, cardW, 28, 0xFF282F42);
        g.fill(cardX, cardY, cardX + cardW, cardY + 1, GOLD);
        g.drawCenteredString(this.font, playerName, cx, cardY + 5, IVORY);
        g.drawCenteredString(this.font, subTag, cx, cardY + 16, GOLD);
    }

    private void renderFloatingEmbers(GuiGraphics g, float t) {
        for (int i = 0; i < 42; i++) {
            float seed = i * 1.6180339f;
            float x = ((seed * 419.3f + Mth.sin(t * (0.45f + (i % 3) * 0.2f) + seed * 3f) * 24f) % this.width + this.width) % this.width;
            float speed = 10f + (i % 6) * 5.2f;
            float y = this.height - (((t * speed + i * 31.7f) % (this.height + 24)));
            float flick = 0.35f + 0.65f * Mth.sin(t * (2.5f + (i % 4)) + seed * 5f);
            int a = Mth.clamp((int) (flick * 165f), 12, 185);
            int sz = (i % 5 == 0) ? 2 : 1;
            int rgb = (i % 4 == 0) ? 0xFFE599 : ((i % 2 == 0) ? 0xFF4D58 : 0xB8323B);
            g.fill((int) x, (int) y, (int) x + sz, (int) y + sz, (a << 24) | rgb);
        }
    }

    private void startAsyncServerPing(String rawIp) {
        Thread th = new Thread(() -> {
            try {
                ServerAddress addr = ServerAddress.parseString(rawIp);
                String host = addr.getHost();
                int port = addr.getPort();
                long t0 = System.currentTimeMillis();
                try (Socket sock = new Socket()) {
                    sock.connect(new InetSocketAddress(host, port), 2400);
                    sock.setSoTimeout(2400);
                    long rtt = Math.max(1L, System.currentTimeMillis() - t0);
                    DataOutputStream out = new DataOutputStream(sock.getOutputStream());
                    DataInputStream in = new DataInputStream(sock.getInputStream());

                    // Standard Minecraft 1.21.1 Server List Ping Handshake (protocol 767, next state 1)
                    ByteArrayOutputStream hs = new ByteArrayOutputStream();
                    DataOutputStream hsd = new DataOutputStream(hs);
                    writeVarInt(hsd, 0x00);
                    writeVarInt(hsd, 767);
                    byte[] hostBytes = host.getBytes(StandardCharsets.UTF_8);
                    writeVarInt(hsd, hostBytes.length);
                    hsd.write(hostBytes);
                    hsd.writeShort(port);
                    writeVarInt(hsd, 1);

                    byte[] hsBytes = hs.toByteArray();
                    writeVarInt(out, hsBytes.length);
                    out.write(hsBytes);
                    // Status Request packet (0x00)
                    writeVarInt(out, 1);
                    writeVarInt(out, 0x00);
                    out.flush();

                    readVarInt(in); // packet length
                    int pid = readVarInt(in);
                    if (pid == 0x00) {
                        int strLen = readVarInt(in);
                        byte[] buf = new byte[Math.min(strLen, 65536)];
                        in.readFully(buf);
                        String json = new String(buf, StandardCharsets.UTF_8);
                        Matcher mo = Pattern.compile("\"online\"\\s*:\\s*(\\d+)").matcher(json);
                        Matcher mm = Pattern.compile("\"max\"\\s*:\\s*(\\d+)").matcher(json);
                        if (mo.find()) this.pingOnline = Integer.parseInt(mo.group(1));
                        if (mm.find()) this.pingMax = Integer.parseInt(mm.group(1));
                        this.pingMs = rtt;
                        this.pingState = 1;
                        return;
                    }
                }
            } catch (Exception ignored) {}
            this.pingState = -1;
        }, "Phobia-ServerPing");
        th.setDaemon(true);
        th.start();
    }

    private static void writeVarInt(DataOutputStream out, int val) throws java.io.IOException {
        while ((val & ~0x7F) != 0) {
            out.writeByte((val & 0x7F) | 0x80);
            val >>>= 7;
        }
        out.writeByte(val);
    }

    private static int readVarInt(DataInputStream in) throws java.io.IOException {
        int res = 0, shift = 0;
        while (true) {
            byte b = in.readByte();
            res |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return res;
            shift += 7;
            if (shift > 35) throw new java.io.IOException("VarInt too big");
        }
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    // =========================================================================
    // BESPOKE STUDIO OBSIDIAN & BURNISHED GOLD BUTTON (ZERO 2011 GRAY STONE!)
    // =========================================================================
    private static final class PhobiaButton extends AbstractButton {
        private final int accentRgb;
        private final boolean hero;
        private final OnPress onPress;
        private float hoverAnim = 0f;

        interface OnPress { void run(PhobiaButton btn); }

        PhobiaButton(int x, int y, int w, int h, Component msg, int accentArgb, boolean hero, OnPress onPress) {
            super(x, y, w, h, msg);
            this.accentRgb = accentArgb & 0xFFFFFF;
            this.hero = hero;
            this.onPress = onPress;
        }

        @Override
        public void onPress() {
            this.onPress.run(this);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean hov = this.isHoveredOrFocused();
            this.hoverAnim = Mth.clamp(this.hoverAnim + (hov ? 0.18f : -0.14f), 0f, 1f);

            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            int h = this.getHeight();

            // Outer drop shadow & hover glow
            g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x66000000);
            if (hoverAnim > 0.02f) {
                int ga = (int) (hoverAnim * (hero ? 58f : 38f));
                g.fill(x - 2, y - 2, x + w + 2, y + h + 2, (ga << 24) | accentRgb);
            }

            // Obsidian gradient body (richer crimson-obsidian tint for Hero Server button!)
            int topCol = hero ? (hov ? 0xE83B1218 : 0xDC230D12) : (hov ? 0xE2181E2C : 0xCC0C0F17);
            int botCol = hero ? (hov ? 0xE8240B10 : 0xDC14080C) : (hov ? 0xE2111622 : 0xCC090B11);
            g.fillGradient(x, y, x + w, y + h, topCol, botCol);

            // Crisp frame + animated gilded border
            int borderCol = hov ? (0xFF000000 | accentRgb) : (hero ? 0xFFA6813B : 0xFF283044);
            drawBorder(g, x, y, w, h, borderCol);

            // Animated left accent bar
            int barW = hero ? 3 : (hov ? 3 : 2);
            int barCol = (0xFF000000 | (hero ? CRIMSON_BRIGHT : accentRgb));
            g.fill(x, y, x + barW, y + h, barCol);

            // Subtle top specular highlight
            g.fill(x + barW, y + 1, x + w - 1, y + 2, hero ? 0x44FFE599 : 0x1EFFFFFF);

            // Crisp centered label with subtle +1px hover lift
            Font font = Minecraft.getInstance().font;
            int textCol = hov ? (hero ? GOLD_BRIGHT : IVORY) : (hero ? GOLD_BRIGHT : 0xFFD8DEE9);
            int tx = x + w / 2 + (int) (hoverAnim * 2f);
            int ty = y + (h - 8) / 2;
            g.drawCenteredString(font, this.getMessage(), tx, ty, textCol);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
