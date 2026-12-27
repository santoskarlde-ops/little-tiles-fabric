package team.creative.littletiles.fabric;

import net.fabricmc.api.ModInitializer;
import team.creative.littletiles.LittleTiles;

/** Original mod by CreativeMD and N247S (LGPL-3.0). */
public class LittleTilesFabric implements ModInitializer {
    
    @Override
    public void onInitialize() {
        PlayerPlacementData.init();
        LittleTiles.init();
    }
}
