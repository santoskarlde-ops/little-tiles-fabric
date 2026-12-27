package team.creative.littletiles.client.gui;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

import org.joml.Matrix3f;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.resources.Identifier;
import team.creative.creativecore.client.render.gui.CreativeGuiGraphics;
import team.creative.creativecore.common.util.math.box.ABB;
import team.creative.creativecore.common.util.math.box.BoxesVoxelShape;
import team.creative.littletiles.LittleTiles;

/** Draws the content of an animation viewer into a texture, which is then placed in the gui. */
@Environment(EnvType.CLIENT)
public class GuiAnimationPipRenderer extends PictureInPictureRenderer<GuiAnimationPipRenderer.ViewerState> {
    
    private static final RenderType ON_TOP = RenderType.create("littletiles_gui_lines", RenderSetup.builder(RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET).withLocation(
        Identifier.fromNamespaceAndPath(LittleTiles.MODID, "pipeline/gui_lines")).withCull(false).withDepthStencilState(Optional.empty()).build()).createRenderSetup());
    
    /** The one being submitted at the moment */
    @Nullable
    private static ViewerState current;
    
    private final ProjectionMatrixBuffer projectionBuffer = new ProjectionMatrixBuffer("LittleTiles animation viewer");
    
    /** Has to be called before the game renderer is created (client initialization). */
    public static void register() {
        PictureInPictureRendererRegistry.register(context -> new GuiAnimationPipRenderer());
    }
    
    public static Matrix4f perspective(float fov, float width, float height, float near, float far) {
        return new Matrix4f().setPerspective((float) Math.toRadians(fov), width / height, far, near, zZeroToOne()); // Depth is reversed
    }
    
    public static Matrix4f orthographic(float width, float height, float far) {
        return new Matrix4f().setOrtho(-width / 2, width / 2, -height / 2, height / 2, far, 0, zZeroToOne());
    }
    
    private static boolean zZeroToOne() {
        return RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
    }
    
    /** @param view
     *            transforms the coordinates of the content into the ones of the camera (looking along negative z). It may only be scaled by the same factor for all axes. */
    public static void add(GuiGraphicsExtractor graphics, int width, int height, Matrix4f projection, Matrix4f view, BiConsumer<PoseStack, SubmitNodeCollector> content) {
        if (width <= 0 || height <= 0)
            return;
        CreativeGuiGraphics creative = CreativeGuiGraphics.as(graphics);
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        ScreenRectangle scissor = creative.peekScissor();
        ScreenRectangle bounds = PictureInPictureRenderState.getBounds(0, 0, width, height, pose, scissor);
        creative.guiRenderState().addPicturesInPictureState(new ViewerState(width, height, pose, scissor, bounds, projection, view, content));
    }
    
    /** Draws the edges of the boxes. The lines of vanilla cannot be used as their width depends on the size of the window instead of the texture.
     * 
     * @param width
     *            in gui pixels
     * @param onTop
     *            if they should be visible through blocks */
    // shortcut: edges of slopes are the ones of the box around them (see ABB), use the vector fans of the box if that is not good enough
    public static void submitLines(PoseStack pose, SubmitNodeCollector collector, List<ABB> boxes, float width, int color, boolean onTop) {
        if (boxes.isEmpty())
            return;
        ViewerState state = current;
        collector.submitCustomGeometry(pose, onTop ? ON_TOP : RenderTypes.debugQuads(), (last, consumer) -> {
            LineDrawer drawer = new LineDrawer(state, last.pose(), consumer, width, color);
            BoxesVoxelShape.create(boxes).forAllEdges(drawer::line);
        });
    }
    
    @Override
    public Class<ViewerState> getRenderStateClass() {
        return ViewerState.class;
    }
    
    @Override
    protected String getTextureLabel() {
        return "littletiles animation viewer";
    }
    
    @Override
    protected void renderToTexture(ViewerState state, PoseStack ignored, SubmitNodeCollector collector) {
        // Same as in the level: rotation of the camera is applied by the shader and its position is part of the pose. It keeps the lighting attached to the blocks and is required to sort quads.
        Matrix3f rotation = new Matrix3f(state.view);
        RenderSystem.getModelViewStack().set(new Matrix4f(rotation));
        RenderSystem.setProjectionMatrix(projectionBuffer.getBuffer(state.projection), ProjectionType.PERSPECTIVE);
        Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.LEVEL);
        
        Vector3f position = rotation.invert(new Matrix3f()).transform(state.view.getTranslation(new Vector3f()));
        PoseStack pose = new PoseStack();
        pose.translate(position.x, position.y, position.z);
        current = state;
        try {
            state.content.accept(pose, collector);
        } finally {
            current = null;
        }
    }
    
    @Override
    public void close() {
        super.close();
        projectionBuffer.close();
    }
    
    public static record ViewerState(int x1, int y1, Matrix3x2fc pose, @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds, Matrix4f projection, Matrix4f view, BiConsumer<PoseStack, SubmitNodeCollector> content) implements PictureInPictureRenderState {
        
        @Override
        public int x0() {
            return 0;
        }
        
        @Override
        public int y0() {
            return 0;
        }
        
        @Override
        public float scale() {
            return 1;
        }
    }
    
    /** Turns lines into quads which face the camera and have a constant width on the screen. */
    private static class LineDrawer {
        
        private final Matrix4f pose;
        private final VertexConsumer consumer;
        private final int color;
        private final float width;
        
        private final Matrix4f clip;
        private final Vector3f forward;
        private final boolean perspective;
        /** Size of a gui pixel at a distance of 1 */
        private final float pixel;
        
        public LineDrawer(ViewerState state, Matrix4f pose, VertexConsumer consumer, float width, int color) {
            this.pose = pose;
            this.consumer = consumer;
            this.width = width;
            this.color = color;
            Matrix4f rotation = new Matrix4f(new Matrix3f(state.view));
            this.clip = new Matrix4f(state.projection).mul(rotation);
            Vector4f row = rotation.getRow(2, new Vector4f());
            this.forward = new Vector3f(-row.x, -row.y, -row.z).normalize();
            this.perspective = state.projection.m33() == 0;
            this.pixel = 2 / (state.y1 * state.projection.m11() * rotation.getScale(new Vector3f()).y);
        }
        
        private float pixel(Vector3f vec) {
            return Math.max(clip.m03() * vec.x + clip.m13() * vec.y + clip.m23() * vec.z + clip.m33(), 0.05F) * pixel;
        }
        
        public void line(double x1, double y1, double z1, double x2, double y2, double z2) {
            Vector3f start = pose.transformPosition(new Vector3f((float) x1, (float) y1, (float) z1));
            Vector3f end = pose.transformPosition(new Vector3f((float) x2, (float) y2, (float) z2));
            Vector3f view = perspective ? start.add(end, new Vector3f()).normalize() : forward;
            Vector3f side = end.sub(start, new Vector3f()).cross(view);
            if (side.lengthSquared() < 1E-10F) // Looking along the line
                return;
            side.normalize();
            
            float startPixel = pixel(start);
            float endPixel = pixel(end);
            // A bit closer to the camera, otherwise it would be inside of the block
            start.fma(-2 * startPixel, view);
            end.fma(-2 * endPixel, view);
            
            float startWidth = startPixel * width / 2;
            float endWidth = endPixel * width / 2;
            consumer.addVertex(start.x - side.x * startWidth, start.y - side.y * startWidth, start.z - side.z * startWidth).setColor(color);
            consumer.addVertex(start.x + side.x * startWidth, start.y + side.y * startWidth, start.z + side.z * startWidth).setColor(color);
            consumer.addVertex(end.x + side.x * endWidth, end.y + side.y * endWidth, end.z + side.z * endWidth).setColor(color);
            consumer.addVertex(end.x - side.x * endWidth, end.y - side.y * endWidth, end.z - side.z * endWidth).setColor(color);
        }
    }
    
}
