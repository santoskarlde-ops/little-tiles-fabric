package team.creative.creativecore.client.render.box;

import java.util.List;
import java.util.function.Consumer;

import team.creative.creativecore.common.util.math.base.Facing;
import team.creative.creativecore.common.util.math.geo.VectorFan;

/** Access to the faces of a render box. CreativeCore keeps them protected and has its own preview drawing disabled in 26.3. */
public final class RenderBoxFans {
    
    private RenderBoxFans() {}
    
    public static void forEach(RenderBox box, Consumer<VectorFan> consumer) {
        for (Facing facing : Facing.values()) {
            Object quads = box.getRenderQuads(facing);
            if (quads instanceof List list)
                ((List<VectorFan>) list).forEach(consumer);
            else if (quads instanceof VectorFan fan)
                consumer.accept(fan);
        }
    }
    
}
