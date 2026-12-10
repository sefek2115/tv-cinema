package pl.mediablocks;

import net.fabricmc.api.ModInitializer;
import pl.mediablocks.network.MediaNetworking;

public class MediaBlocks implements ModInitializer {

    public static final String MOD_ID = "mediablocks";

    @Override
    public void onInitialize() {
        ModBlocks.register();
        ModBlockEntities.init();
        MediaNetworking.register();
    }
}
