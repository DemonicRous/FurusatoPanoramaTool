package com.demonicrous.furusato.panorama;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.IntBuffer;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

@SideOnly(Side.CLIENT)
public final class PanoramaCaptureHandler {
    private static final float[] YAW_OFFSETS = { 0, 90, 180, -90, 0, 0 };
    private static final float[] PITCHES = { 0, 0, 0, 0, -90, 90 };
    private final KeyBinding captureKey;
    private boolean capturing;
    private int face;
    private int framesToWait;
    private float baseYaw;
    private float originalYaw;
    private float originalPitch;
    private float originalFov;
    private boolean originalHideGui;
    private boolean originalViewBobbing;
    private int originalThirdPerson;
    private File outputDirectory;

    public PanoramaCaptureHandler(KeyBinding captureKey) {
        this.captureKey = captureKey;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!capturing && captureKey.isPressed() && minecraft.player != null && minecraft.world != null) {
            begin(minecraft);
        }
        if (capturing && (minecraft.player == null || minecraft.world == null)) {
            restore(minecraft, false);
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (!capturing || event.phase != TickEvent.Phase.END) return;
        if (framesToWait-- > 0) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        try {
            saveSquareFramebuffer(minecraft, new File(outputDirectory, "panorama_" + face + ".png"));
            face++;
            if (face >= 6) {
                restore(minecraft, true);
            } else {
                orient(minecraft);
                framesToWait = 2;
            }
        } catch (IOException error) {
            message(minecraft, TextFormatting.RED + "Panorama capture failed: " + error.getMessage());
            restore(minecraft, false);
        }
    }

    private void begin(Minecraft minecraft) {
        GameSettings settings = minecraft.gameSettings;
        originalYaw = minecraft.player.rotationYaw;
        originalPitch = minecraft.player.rotationPitch;
        baseYaw = Math.round(originalYaw / 90.0F) * 90.0F;
        originalFov = settings.fovSetting;
        originalHideGui = settings.hideGUI;
        originalViewBobbing = settings.viewBobbing;
        originalThirdPerson = settings.thirdPersonView;
        settings.fovSetting = 90.0F;
        settings.hideGUI = true;
        settings.viewBobbing = false;
        settings.thirdPersonView = 0;
        face = 0;
        framesToWait = 3;
        outputDirectory = new File(minecraft.gameDir,
                "screenshots/furusato_panorama/" + new SimpleDateFormat("yyyy-MM-dd_HH.mm.ss").format(new Date()));
        if (!outputDirectory.mkdirs() && !outputDirectory.isDirectory()) {
            message(minecraft, TextFormatting.RED + "Could not create panorama output directory");
            restore(minecraft, false);
            return;
        }
        capturing = true;
        orient(minecraft);
        message(minecraft, TextFormatting.YELLOW + "Capturing panorama. Keep the game focused...");
    }

    private void orient(Minecraft minecraft) {
        minecraft.player.rotationYaw = baseYaw + YAW_OFFSETS[face];
        minecraft.player.prevRotationYaw = minecraft.player.rotationYaw;
        minecraft.player.rotationPitch = PITCHES[face];
        minecraft.player.prevRotationPitch = minecraft.player.rotationPitch;
    }

    private void restore(Minecraft minecraft, boolean success) {
        if (minecraft.player != null) {
            minecraft.player.rotationYaw = originalYaw;
            minecraft.player.prevRotationYaw = originalYaw;
            minecraft.player.rotationPitch = originalPitch;
            minecraft.player.prevRotationPitch = originalPitch;
        }
        GameSettings settings = minecraft.gameSettings;
        settings.fovSetting = originalFov;
        settings.hideGUI = originalHideGui;
        settings.viewBobbing = originalViewBobbing;
        settings.thirdPersonView = originalThirdPerson;
        capturing = false;
        if (success) {
            message(minecraft, TextFormatting.GREEN + "Panorama saved: " + outputDirectory.getPath());
        }
    }

    private static void saveSquareFramebuffer(Minecraft minecraft, File output) throws IOException {
        Framebuffer framebuffer = minecraft.getFramebuffer();
        boolean framebufferEnabled = OpenGlHelper.isFramebufferEnabled();
        int width = framebufferEnabled ? framebuffer.framebufferTextureWidth : minecraft.displayWidth;
        int height = framebufferEnabled ? framebuffer.framebufferTextureHeight : minecraft.displayHeight;
        IntBuffer buffer = BufferUtils.createIntBuffer(width * height);
        int[] pixels = new int[width * height];
        int previousPackAlignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
        int previousUnpackAlignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        buffer.clear();
        GL11.glReadPixels(0, 0, width, height, GL12.GL_BGRA,
                GL12.GL_UNSIGNED_INT_8_8_8_8_REV, buffer);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, previousPackAlignment);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, previousUnpackAlignment);
        buffer.get(pixels);
        TextureUtil.processPixelValues(pixels, width, height);
        int visibleWidth = framebufferEnabled ? framebuffer.framebufferWidth : width;
        int visibleHeight = framebufferEnabled ? framebuffer.framebufferHeight : height;
        BufferedImage full = new BufferedImage(visibleWidth, visibleHeight, BufferedImage.TYPE_INT_ARGB);
        if (framebufferEnabled) {
            int top = framebuffer.framebufferTextureHeight - framebuffer.framebufferHeight;
            for (int y = top; y < framebuffer.framebufferTextureHeight; y++) {
                full.setRGB(0, y - top, visibleWidth, 1, pixels, y * width, width);
            }
        } else {
            full.setRGB(0, 0, width, height, pixels, 0, width);
        }
        int size = Math.min(visibleWidth, visibleHeight);
        BufferedImage square = full.getSubimage(
                (visibleWidth - size) / 2, (visibleHeight - size) / 2, size, size);
        ImageIO.write(square, "png", output);
    }

    private static void message(Minecraft minecraft, String text) {
        if (minecraft.player != null) minecraft.player.sendMessage(new TextComponentString(text));
    }
}
