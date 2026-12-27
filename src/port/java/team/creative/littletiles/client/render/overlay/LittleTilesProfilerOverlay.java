package team.creative.littletiles.client.render.overlay;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import team.creative.creativecore.common.util.type.list.Pair;
import team.creative.creativecore.common.util.type.list.PairList;
import team.creative.littletiles.LittleTiles;

/** Shows how many tile blocks have been meshed during the last second and how long it took on average. */
public class LittleTilesProfilerOverlay {
    
    private static final int UPDATE_TIME = 20;
    private static int updateTicker = 0;
    
    /** Null while not active. Filled by the meshing threads. */
    private static volatile List<Long> durations;
    private static int meshed;
    private static long averageDuration;
    
    private static DecimalFormat df = new DecimalFormat("0.##");
    private static final Minecraft mc = Minecraft.getInstance();
    
    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(LittleTiles.MODID, "profiler"), (graphics, tickDelta) -> render(graphics));
    }
    
    public static boolean isActive() {
        return durations != null;
    }
    
    private static String format(Object value) {
        if (value instanceof Double || value instanceof Float)
            return df.format(value);
        return value.toString();
    }
    
    private static String format(PairList<String, Object> details) {
        StringBuilder builder = new StringBuilder();
        boolean first = true;
        for (Pair<String, Object> pair : details) {
            if (!first)
                builder.append(",");
            else
                first = false;
            builder.append(ChatFormatting.YELLOW + pair.key + ChatFormatting.RESET + ":" + format(pair.value));
        }
        return builder.toString();
    }
    
    public static void start() {
        meshed = 0;
        averageDuration = 0;
        durations = new ArrayList<>();
    }
    
    public static void stop() {
        durations = null;
    }
    
    /** @param duration
     *            in nanoseconds */
    public static void finishBuildingCache(long duration) {
        var durations = LittleTilesProfilerOverlay.durations;
        if (durations != null)
            synchronized (durations) {
                durations.add(duration);
            }
    }
    
    private static void tick() {
        var durations = LittleTilesProfilerOverlay.durations;
        if (durations == null || ++updateTicker < UPDATE_TIME)
            return;
        updateTicker = 0;
        synchronized (durations) {
            meshed = durations.size();
            averageDuration = (long) durations.stream().mapToLong(Long::longValue).average().orElse(0);
            durations.clear();
        }
    }
    
    private static void render(GuiGraphicsExtractor graphics) {
        if (!isActive() || mc.isPaused() || mc.gui.hud.isHidden() || mc.level == null)
            return;
        
        PairList<String, Object> details = new PairList<>();
        details.add("Meshed", meshed);
        details.add("Average", averageDuration > 1000000 ? format(averageDuration / 1000000D) + "ms" : format(averageDuration / 1000D) + "us");
        
        String text = format(details);
        graphics.fill(1, 1, 2 + mc.font.width(text) + 1, 1 + mc.font.lineHeight, -1873784752);
        graphics.text(mc.font, text, 2, 2, 0xFFE0E0E0);
    }
    
}
