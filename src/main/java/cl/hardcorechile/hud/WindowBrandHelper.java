package cl.hardcorechile.hud;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Sets our custom Phobia Hardcore pixel-art icon (16x16, 32x32, 64x64)
 * on the native Windows titlebar and taskbar cleanly via GLFW!
 */
public final class WindowBrandHelper {
    private static final ResourceLocation[] ICON_LOCATIONS = {
            ResourceLocation.fromNamespaceAndPath("hardcorechilehud", "textures/gui/phobia_icon_16.png"),
            ResourceLocation.fromNamespaceAndPath("hardcorechilehud", "textures/gui/phobia_icon_32.png"),
            ResourceLocation.fromNamespaceAndPath("hardcorechilehud", "textures/gui/phobia_icon_64.png")
    };

    private WindowBrandHelper() {}

    public static void applyWindowIcon(Minecraft mc) {
        if (mc == null || mc.getWindow() == null) return;
        List<NativeImage> images = new ArrayList<>();
        List<ByteBuffer> buffers = new ArrayList<>();
        try {
            for (ResourceLocation loc : ICON_LOCATIONS) {
                Optional<Resource> res = mc.getResourceManager().getResource(loc);
                if (res.isEmpty()) continue;
                try (InputStream is = res.get().open()) {
                    NativeImage img = NativeImage.read(is);
                    images.add(img);
                    int w = img.getWidth();
                    int h = img.getHeight();
                    ByteBuffer buf = MemoryUtil.memAlloc(w * h * 4);
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            // NativeImage.getPixelRGBA returns ABGR little-endian in MC 1.21.1
                            int abgr = img.getPixelRGBA(x, y);
                            buf.put((byte) (abgr & 0xFF));          // R
                            buf.put((byte) ((abgr >> 8) & 0xFF));   // G
                            buf.put((byte) ((abgr >> 16) & 0xFF));  // B
                            buf.put((byte) ((abgr >> 24) & 0xFF));  // A
                        }
                    }
                    buf.flip();
                    buffers.add(buf);
                }
            }
            if (!images.isEmpty()) {
                try (MemoryStack stack = MemoryStack.stackPush()) {
                    GLFWImage.Buffer iconBuf = GLFWImage.malloc(images.size(), stack);
                    for (int i = 0; i < images.size(); i++) {
                        iconBuf.position(i);
                        iconBuf.width(images.get(i).getWidth());
                        iconBuf.height(images.get(i).getHeight());
                        iconBuf.pixels(buffers.get(i));
                    }
                    iconBuf.position(0);
                    GLFW.glfwSetWindowIcon(mc.getWindow().getWindow(), iconBuf);
                }
                HardcoreChileHudClient.LOGGER.info("Applied custom Phobia Hardcore window/taskbar icon ({} sizes).", images.size());
            }
        } catch (Throwable t) {
            HardcoreChileHudClient.LOGGER.warn("Could not apply custom window icon: {}", t.getMessage());
        } finally {
            for (ByteBuffer b : buffers) MemoryUtil.memFree(b);
            for (NativeImage img : images) img.close();
        }
    }
}
