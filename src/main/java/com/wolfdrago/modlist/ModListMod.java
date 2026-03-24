package com.wolfdrago.modlist;

import com.mojang.logging.LogUtils;
import com.wolfdrago.modlist.screen.ModListScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(ModListMod.MODID)
public class ModListMod {

    public static final String MODID = "modlistmod";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ModListMod() {
        if (FMLEnvironment.dist.isClient()) {
            MinecraftForge.EVENT_BUS.register(new ClientEvents());
        }
    }

    @Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD, modid = MODID)
    private static class ModBusEvents {
        @SubscribeEvent
        public static void setupClient(FMLClientSetupEvent event) {
            // Client setup if needed
        }
    }

    public static class ClientEvents {
        @SubscribeEvent
        public void onScreenInit(ScreenEvent.Init.Post event) {
            if (event.getScreen() instanceof TitleScreen screen) {
                int x = screen.width / 2 + 104;
                int y = screen.height / 4 + 72;
                event.addListener(Button.builder(
                    Component.literal("Mod Matcher"),
                    btn -> Minecraft.getInstance().setScreen(new ModListScreen(screen))
                ).pos(x, y).size(80, 20).build());
            }
        }
    }
}
