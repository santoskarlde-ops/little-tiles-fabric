package team.creative.littletiles.common.config;

import team.creative.creativecore.Side;
import team.creative.creativecore.common.config.api.CreativeConfig;
import team.creative.creativecore.common.config.api.ICreativeConfig;

public class LittleConfigRendering implements ICreativeConfig {
    
    @CreativeConfig
    public boolean highlightStructureBox = true;
    
    @CreativeConfig
    public boolean previewLines = false;
    
    @CreativeConfig
    public double previewLineThickness = 2;
    
    public boolean darkerPreviewBoxShading = false;
    
    @CreativeConfig
    public boolean enableRandomDisplayTick = false;
    
    @CreativeConfig
    public boolean showTooltip = true;
    
    @CreativeConfig
    public int itemCacheDuration = 5000;
    
    @CreativeConfig
    public int itemLowResolutionBoxCount = 1000;
    
    @CreativeConfig
    public int connectedShapeBlocksLimit = 128;
    
    @CreativeConfig
    public int wrenchInfoRange = 5;
    
    @CreativeConfig
    public double wrenchInfoRefresh = 1;
    
    @Override
    public void configured(Side side) {}
    
}
