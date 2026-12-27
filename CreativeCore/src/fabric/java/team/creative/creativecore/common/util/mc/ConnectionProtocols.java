package team.creative.creativecore.common.util.mc;

import net.minecraft.network.ProtocolInfo;

/** Implemented by ConnectionMixin, mixin classes cannot be referenced directly */
public interface ConnectionProtocols {
    
    public ProtocolInfo<?> creativecore$inbound();
    
    public ProtocolInfo<?> creativecore$outbound();
    
}
