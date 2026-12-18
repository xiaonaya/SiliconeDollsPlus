package dev.anvilcraft.rg.sdp;

import com.mojang.logging.LogUtils;
import dev.anvilcraft.rg.sdp.network.DollNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(SiliconeDollsPlus.MODID)
public class SiliconeDollsPlus {
    public static final String MODID = "silicone_dolls_plus";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SiliconeDollsPlus(IEventBus modBus, ModContainer container) {
        DollNetwork.register(modBus);
        if (FMLEnvironment.dist.isClient()) {
            dev.anvilcraft.rg.sdp.client.ClientSetup.init(modBus);
        }
    }
}
