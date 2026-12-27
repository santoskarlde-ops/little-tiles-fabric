package team.creative.creativecore.common.util.mc;

import net.minecraft.network.Connection;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.PacketFlow;

public class ConnectionUtils {
    
    /** @param flow direction of the packets to en-/decode */
    public static ProtocolInfo<?> getProtocolInfo(Connection connection, PacketFlow flow) {
        var protocols = (ConnectionProtocols) connection;
        return flow == connection.getReceiving() ? protocols.creativecore$inbound() : protocols.creativecore$outbound();
    }
    
}
