package dev.anya.themenuworks;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import dev.anya.themenuworks.client.ClientRuntime;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = MenuWorks.ID, dist = Dist.CLIENT)
public final class MenuWorks {
    public static final String ID = "themenuworks";
    public MenuWorks() {
        ClientRuntime runtime = new ClientRuntime();
        NeoForge.EVENT_BUS.addListener(runtime::tick);
        NeoForge.EVENT_BUS.addListener(runtime::opening);
        NeoForge.EVENT_BUS.addListener(runtime::initScreen);
        NeoForge.EVENT_BUS.addListener(runtime::keyPressed);
    }
}
