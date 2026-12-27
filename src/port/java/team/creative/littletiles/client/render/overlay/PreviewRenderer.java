package team.creative.littletiles.client.render.overlay;

import java.util.List;
import java.util.Optional;

import javax.annotation.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import it.unimi.dsi.fastutil.ints.Int2BooleanFunction;
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhases;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import team.creative.creativecore.client.render.box.RenderBox;
import team.creative.creativecore.client.render.box.RenderBoxFans;
import team.creative.creativecore.client.render.face.VectorFanClient;
import team.creative.creativecore.common.util.math.box.ABB;
import team.creative.creativecore.common.util.math.box.AlignedBox;
import team.creative.creativecore.common.util.math.vec.Vec3f;
import team.creative.creativecore.common.util.mc.ColorUtils;
import team.creative.creativecore.common.util.mc.PlayerUtils;
import team.creative.creativecore.common.util.mc.TickUtils;
import team.creative.littletiles.LittleTiles;
import team.creative.littletiles.client.action.LittleActionHandlerClient;
import team.creative.littletiles.client.render.tile.LittleRenderBox;
import team.creative.littletiles.client.tool.shaper.ShapePosition;
import team.creative.littletiles.common.block.little.tile.LittleTileContext;
import team.creative.littletiles.common.level.context.ILittleLevelContext;
import team.creative.littletiles.common.math.box.LittleBox;
import team.creative.littletiles.common.math.box.LittleBoxAbsolute;
import team.creative.littletiles.common.math.box.collection.LittleBoxes;

public class PreviewRenderer {
    
    public static void renderShape(PoseStack pose, VertexConsumer consumer, VoxelShape shape, double x, double y, double z, float red, float green, float blue, float alpha) {
        PoseStack.Pose posestack$pose = pose.last();
        float lineWidth = Minecraft.getInstance().gameRenderer.gameRenderState().windowRenderState.appropriateLineWidth;
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            float f = (float) (x2 - x1);
            float f1 = (float) (y2 - y1);
            float f2 = (float) (z2 - z1);
            float f3 = Mth.sqrt(f * f + f1 * f1 + f2 * f2);
            f /= f3;
            f1 /= f3;
            f2 /= f3;
            consumer.addVertex(posestack$pose.pose(), (float) (x1 + x), (float) (y1 + y), (float) (z1 + z)).setColor(red, green, blue, alpha).setNormal(posestack$pose, f, f1, f2)
                    .setLineWidth(lineWidth);
            consumer.addVertex(posestack$pose.pose(), (float) (x2 + x), (float) (y2 + y), (float) (z2 + z)).setColor(red, green, blue, alpha).setNormal(posestack$pose, f, f1, f2)
                    .setLineWidth(lineWidth);
        });
    }
    
    // The pipelines have to be registered before the first resource load, so this class is loaded at client init (see PreviewManager)
    private static final RenderType FILL = fill("preview_fill", BlendFunction.TRANSLUCENT);
    /** Darkens the world instead of drawing a white box on it. Expects the vertex colors at a quarter of their brightness. */
    private static final RenderType DARKER_FILL = fill("preview_fill_darker", new BlendFunction(BlendFactor.ONE, BlendFactor.ONE_MINUS_DST_COLOR, BlendFactor.ONE, BlendFactor.ZERO));
    private static final RenderType SEE_THROUGH_LINES = RenderType.create(LittleTiles.MODID + "_see_through_lines", RenderSetup.builder(RenderPipelines.register(RenderPipeline
            .builder(RenderPipelines.LINES_SNIPPET).withLocation(Identifier.fromNamespaceAndPath(LittleTiles.MODID, "pipeline/see_through_lines")).withColorTargetState(
                new ColorTargetState(BlendFunction.TRANSLUCENT)).withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false)).build())).setOitPipelines(RenderPipelines
                        .register(OitPipelineSet.builder(LittleTiles.MODID + "_see_through_lines", RenderPipeline.builder(RenderPipelines.OIT_LINES_SNIPPET)).withoutDepthTest().build()))
            .createRenderSetup());
    
    /** Different render types in the same order are not drawn in a fixed sequence. */
    private static final int ORDER_FILL = 0;
    private static final int ORDER_LINES = 1;
    private static final int ORDER_SEE_THROUGH = 2;
    
    private static RenderType fill(String name, BlendFunction blend) {
        return RenderType.create(LittleTiles.MODID + "_" + name, RenderSetup.builder(RenderPipelines.register(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET).withLocation(
            Identifier.fromNamespaceAndPath(LittleTiles.MODID, "pipeline/" + name)).withColorTargetState(new ColorTargetState(blend)).withCull(true).build())).setOitPipelines(
                RenderPipelines.register(OitPipelineSet.builder(LittleTiles.MODID + "_" + name, RenderPipeline.builder(RenderPipelines.OIT_DEBUG_FILLED_SNIPPET).withCull(true)).build()))
                .sortOnUpload().setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).createRenderSetup());
    }
    
    /** For recording. Not to be modified, it is used by multiple threads. */
    public static final PoseStack EMPTY = new PoseStack();
    
    public final PreviewManager manager;
    private SubmitNodeCollector collector;
    
    public PreviewRenderer(PreviewManager manager) {
        this.manager = manager;
    }
    
    public Player player() {
        return manager.player();
    }
    
    public Level level() {
        return manager.level();
    }
    
    public BlockHitResult blockHit() {
        return manager.blockHit();
    }
    
    public Level blockHitLevel() {
        return manager.blockHitLevel();
    }
    
    public ILittleLevelContext blockHitContext() {
        return manager.blockHitContext();
    }
    
    public boolean isUsingSecondMode() {
        return LittleActionHandlerClient.isUsingSecondMode();
    }
    
    public LittleTileContext selectFocused(BlockHitResult result) {
        return LittleTileContext.selectFocused(blockHitLevel(), result.getBlockPos(), player());
    }
    
    public float partialTickTime() {
        return TickUtils.getFrameTime(level());
    }
    
    public CameraRenderState camera() {
        return Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
    }
    
    public boolean isVisible(AABB bb) {
        return camera().cullFrustum.isVisible(bb);
    }
    
    public int select(ILittleLevelContext context, List<ShapePosition> positions) {
        int index = -1;
        double distance = Double.MAX_VALUE;
        var player = player();
        float partialTickTime = partialTickTime();
        Vec3 pos = player.getEyePosition(partialTickTime);
        double reach = PlayerUtils.getReach(player);
        Vec3 view = player.getViewVector(partialTickTime);
        Vec3 look = pos.add(view.x * reach, view.y * reach, view.z * reach);
        
        pos = context.toFakeWorld(pos);
        look = context.toFakeWorld(look);
        for (int i = 0; i < positions.size(); i++) {
            Optional<Vec3> result = positions.get(i).getBox().clip(pos, look);
            if (result.isPresent()) {
                double tempDistance = pos.distanceToSqr(result.get());
                if (tempDistance < distance) {
                    index = i;
                    distance = tempDistance;
                }
            }
        }
        return index;
    }
    
    public int selectBox(ILittleLevelContext context, List<LittleBoxAbsolute> positions) {
        int index = -1;
        double distance = Double.MAX_VALUE;
        var player = player();
        float partialTickTime = partialTickTime();
        Vec3 pos = player.getEyePosition(partialTickTime);
        double reach = PlayerUtils.getReach(player);
        Vec3 view = player.getViewVector(partialTickTime);
        Vec3 look = pos.add(view.x * reach, view.y * reach, view.z * reach);
        
        pos = context.toFakeWorld(pos);
        look = context.toFakeWorld(look);
        
        for (int i = 0; i < positions.size(); i++) {
            Optional<Vec3> result = positions.get(i).toAABB().clip(pos, look);
            if (result.isPresent()) {
                double tempDistance = pos.distanceToSqr(result.get());
                if (tempDistance < distance) {
                    index = i;
                    distance = tempDistance;
                }
            }
        }
        return index;
    }
    
    /** Everything rendered by a tool is submitted to the given collector. Only valid while the level collects its submits. */
    void collector(SubmitNodeCollector collector) {
        this.collector = collector;
    }
    
    public SubmitNodeCollector collector() {
        return collector;
    }
    
    private void submit(PoseStack pose, PreviewMesh mesh, RenderType type, int order, int tint, float lineWidth) {
        if (mesh == null || mesh.isEmpty())
            return;
        collector.order(order).submitCustom(SubmitRenderPhases.AFTER_TERRAIN, new CustomFeatureRenderer.Submit(pose.last().copy(), type, (p, consumer) -> mesh.draw(p, consumer, tint,
            lineWidth)));
    }
    
    /** @param tint
     *            multiplied with the color of the mesh */
    public void renderLines(PoseStack pose, PreviewMesh mesh, int tint, float lineWidth, boolean seeThrough) {
        if (seeThrough)
            submit(pose, mesh, SEE_THROUGH_LINES, ORDER_SEE_THROUGH, tint, lineWidth);
        else
            submit(pose, mesh, RenderTypes.linesTranslucentNoDepthWrite(), ORDER_LINES, tint, lineWidth);
    }
    
    private int pulsing() {
        return ARGB.white((float) (Math.sin(System.nanoTime() / 200000000D) * 0.2 + 0.5));
    }
    
    /** Quads which are visible from both sides. */
    public void renderPlanes(PoseStack pose, PreviewMesh mesh) {
        submit(pose, mesh, RenderTypes.debugQuads(), ORDER_FILL, pulsing(), 0);
    }
    
    /** Default look of a preview, dark lines or pulsing boxes. */
    public void renderPreview(PoseStack pose, PreviewMesh mesh, boolean lines) {
        if (lines)
            renderLines(pose, mesh, ARGB.black(0.4F), (float) LittleTiles.CONFIG.rendering.previewLineThickness, false);
        // shortcut: darker shading depends on the color behind the box, which order independent transparency (improved transparency) does not provide, so the normal shading is used there. Needs its own shader.
        else if (LittleTiles.CONFIG.rendering.darkerPreviewBoxShading && !Minecraft.getInstance().gameRenderer.useImprovedTransparency())
            submit(pose, mesh, DARKER_FILL, ORDER_FILL, ARGB.color(255, 64, 64, 64), 0);
        else
            submit(pose, mesh, FILL, ORDER_FILL, pulsing(), 0);
    }
    
    public void buildBox(PoseStack pose, RenderBox box, VertexConsumer builder, int colorAlpha, boolean lines) {
        int red = ColorUtils.red(box.color);
        int green = ColorUtils.green(box.color);
        int blue = ColorUtils.blue(box.color);
        float offX = box.getPreviewOffX();
        float offY = box.getPreviewOffY();
        float offZ = box.getPreviewOffZ();
        float scaleX = box.getPreviewScaleX();
        float scaleY = box.getPreviewScaleY();
        float scaleZ = box.getPreviewScaleZ();
        if (lines) {
            var center = box.getCenter();
            RenderBoxFans.forEach(box, fan -> VectorFanClient.renderLines(fan, pose.last(), builder, offX, offY, offZ, scaleX, scaleY, scaleZ, red, green, blue, colorAlpha, center,
                0.001));
        } else
            RenderBoxFans.forEach(box, fan -> {
                Vec3f[] coords = fan.getCoords();
                for (int i = 1; i < coords.length - 1; i += 2)
                    for (Vec3f vec : new Vec3f[] { coords[0], coords[i], coords[i + 1], coords[Math.min(i + 2, coords.length - 1)] })
                        builder.addVertex(pose.last(), vec.x * scaleX + offX, vec.y * scaleY + offY, vec.z * scaleZ + offZ).setColor(red, green, blue, colorAlpha);
            });
    }
    
    public void buildBox(ABB box, int color, VertexConsumer builder, int colorAlpha, boolean lines) {
        buildBox(EMPTY, new RenderBox(new AlignedBox((float) box.minX, (float) box.minY, (float) box.minZ, (float) box.maxX, (float) box.maxY, (float) box.maxZ)).setColor(color),
            builder, colorAlpha, lines);
    }
    
    public BoxRenderResult buildBoxes(LittleBoxes boxes, boolean lines) {
        PreviewMesh mesh = new PreviewMesh();
        for (LittleBox box : boxes.all()) {
            LittleRenderBox cube = box.getRenderingBox(boxes.getGrid());
            if (cube != null)
                buildBox(EMPTY, cube, mesh, 255, lines);
        }
        return new BoxRenderResult(boxes, boxes.pos, mesh);
    }
    
    public void renderBoxes(ILittleLevelContext context, Vec3 cam, BlockPos pos, boolean lines, PreviewMesh mesh) {
        PoseStack pose = new PoseStack();
        context.transformPose(pose, pos.getX(), pos.getY(), pos.getZ(), cam, partialTickTime());
        renderPreview(pose, mesh, lines);
    }
    
    public void renderPositions(PoseStack pose, ILittleLevelContext context, BlockPos pos, Vec3 cam, List<ShapePosition> positions, @Nullable Int2BooleanFunction marked) {
        pose.pushPose();
        context.transformPose(pose, pos.getX(), pos.getY(), pos.getZ(), cam, partialTickTime());
        for (int i = 0; i < positions.size(); i++) {
            var box = positions.get(i).getBB();
            box.move(-pos.getX(), -pos.getY(), -pos.getZ());
            renderLineBox(pose, box, marked != null && marked.get(i));
        }
        pose.popPose();
    }
    
    public void renderBoxes(PoseStack pose, ILittleLevelContext context, BlockPos pos, Vec3 cam, List<LittleBoxAbsolute> boxes, @Nullable Int2BooleanFunction marked) {
        pose.pushPose();
        context.transformPose(pose, pos.getX(), pos.getY(), pos.getZ(), cam, partialTickTime());
        for (int i = 0; i < boxes.size(); i++) {
            var box = boxes.get(i).toABB();
            box.move(-pos.getX(), -pos.getY(), -pos.getZ());
            renderLineBox(pose, box, marked != null && marked.get(i));
        }
        pose.popPose();
    }
    
    public void renderSeethroughLines(Vec3 cam, BlockPos pos, PreviewMesh mesh, int color) {
        renderSeethroughLines(cam, pos, mesh, color, 0.4F);
    }
    
    /** Colored lines which can be seen through blocks, with a dark border where they are not covered. */
    public void renderSeethroughLines(Vec3 cam, BlockPos pos, PreviewMesh mesh, int color, float alpha) {
        PoseStack pose = new PoseStack();
        pose.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
        renderLines(pose, mesh, ARGB.black(alpha), 4, false);
        renderLines(pose, mesh, ARGB.color(alpha, color), 2, true);
    }
    
    public void renderLineBox(PoseStack pose, ABB box, boolean selected) {
        renderLineBox(pose, box, 4, selected ? 1 : 0);
    }
    
    /** @param selectedWidth
     *            line width of the highlight, 0 if not selected */
    public void renderLineBox(PoseStack pose, ABB box, float lineWidth, float selectedWidth) {
        box.inflate(0.002);
        PreviewMesh mesh = new PreviewMesh();
        buildBox(box, ColorUtils.WHITE, mesh, 255, true);
        renderLines(pose, mesh, ColorUtils.BLACK, lineWidth, false);
        if (selectedWidth > 0)
            renderLines(pose, mesh, ARGB.colorFromFloat(1F, 1F, 0.3F, 0F), selectedWidth, true);
    }
    
    public static record BoxRenderResult(LittleBoxes boxes, BlockPos pos, PreviewMesh data) {}
    
}
