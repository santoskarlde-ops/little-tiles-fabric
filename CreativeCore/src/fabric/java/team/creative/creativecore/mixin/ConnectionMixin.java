package team.creative.creativecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import team.creative.creativecore.common.util.mc.ConnectionProtocols;

@Mixin(Connection.class)
public class ConnectionMixin implements ConnectionProtocols {
    
    @Unique
    private ProtocolInfo<?> inboundInfo;
    
    @Unique
    private ProtocolInfo<?> outboundInfo;
    
    @Inject(method = "setupInboundProtocol", at = @At("HEAD"))
    private <T extends PacketListener> void setupInbound(ProtocolInfo<T> protocolInfo, T packetListener, CallbackInfo info) {
        this.inboundInfo = protocolInfo;
    }
    
    @Inject(method = "setupOutboundProtocol", at = @At("HEAD"))
    private void setupOutbound(ProtocolInfo<?> protocolInfo, CallbackInfo info) {
        this.outboundInfo = protocolInfo;
    }
    
    @Override
    public ProtocolInfo<?> creativecore$inbound() {
        return inboundInfo;
    }
    
    @Override
    public ProtocolInfo<?> creativecore$outbound() {
        return outboundInfo;
    }
    
}
