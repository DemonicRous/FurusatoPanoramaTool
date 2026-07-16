package com.demonicrous.furusato.panorama;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import net.minecraft.client.settings.KeyBinding;

@Mod(
        modid = FurusatoPanoramaTool.MOD_ID,
        name = FurusatoPanoramaTool.NAME,
        version = FurusatoPanoramaTool.VERSION,
        acceptedMinecraftVersions = "[1.12.2]",
        acceptableRemoteVersions = "*",
        clientSideOnly = true
)
@SideOnly(Side.CLIENT)
public final class FurusatoPanoramaTool {
    public static final String MOD_ID = "furusatopanoramatool";
    public static final String NAME = "Furusato Panorama Tool";
    public static final String VERSION = "@VERSION@";

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        KeyBinding capture = new KeyBinding(
                "Capture Furusato panorama",
                Keyboard.KEY_F8,
                "Furusato Panorama Tool"
        );
        ClientRegistry.registerKeyBinding(capture);
        MinecraftForge.EVENT_BUS.register(new PanoramaCaptureHandler(capture));
    }
}
