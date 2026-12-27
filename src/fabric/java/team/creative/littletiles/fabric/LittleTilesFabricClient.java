package team.creative.littletiles.fabric;

import net.fabricmc.api.ClientModInitializer;
import team.creative.littletiles.client.LittleTilesClient;

public class LittleTilesFabricClient implements ClientModInitializer {
    
    @Override
    public void onInitializeClient() {
        LittleTilesClient.init();
    }
}
