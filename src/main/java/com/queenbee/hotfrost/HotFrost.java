package com.queenbee.hotfrost;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** OWA: Hot & Frost. Body temperature, thirst and (soon) armor insulation, built for OWA Origins. */
@Mod(HotFrost.MODID)
public class HotFrost {
    public static final String MODID = "owa_hot_frost";
    public static final Logger LOG = LoggerFactory.getLogger("HotFrost");

    public HotFrost(IEventBus modBus, ModContainer container) {
        SurvivalConfig.load();
        Survival.register(modBus);
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(SurvivalConfig::resolveBlocks));
        modBus.addListener((RegisterPayloadHandlersEvent e) -> SurvivalNet.register(e.registrar("1").optional()));
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent e) -> { SurvivalConfig.load(); SurvivalConfig.resolveBlocks(); });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> SurvivalCommands.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.register(SurvivalTick.class);
        NeoForge.EVENT_BUS.register(SurvivalGuide.class);
        if (FMLEnvironment.dist.isClient()) {
            NeoForge.EVENT_BUS.register(SurvivalHud.class);
            modBus.addListener(SurvivalHud::layers);
            modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e) -> e.register(Survival.SEWING_MENU.get(), SewingScreen::new));
        }
    }
}
