package team.creative.littletiles.client.render.overlay;

import java.util.Arrays;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.ARGB;

/** Recorded vertices of a preview, either lines (two vertices each) or quads (four vertices each). Can be recorded on any thread and submitted every frame afterwards. */
public class PreviewMesh implements VertexConsumer {
    
    private static final int STRIDE = 6;
    
    private float[] vertices = new float[STRIDE * 48];
    private int[] colors = new int[48];
    private int count = 0;
    
    public boolean isEmpty() {
        return count == 0;
    }
    
    public int vertexCount() {
        return count;
    }
    
    /** @param tint
     *            multiplied with the color of every vertex
     * @param lineWidth
     *            only used by line formats */
    public void draw(PoseStack.Pose pose, VertexConsumer consumer, int tint, float lineWidth) {
        for (int i = 0; i < count; i++) {
            int index = i * STRIDE;
            consumer.addVertex(pose, vertices[index], vertices[index + 1], vertices[index + 2]).setColor(ARGB.multiply(colors[i], tint)).setNormal(pose, vertices[index + 3],
                vertices[index + 4], vertices[index + 5]).setLineWidth(lineWidth);
        }
    }
    
    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        if (count == colors.length) {
            colors = Arrays.copyOf(colors, count * 2);
            vertices = Arrays.copyOf(vertices, count * 2 * STRIDE);
        }
        int index = count * STRIDE;
        vertices[index] = x;
        vertices[index + 1] = y;
        vertices[index + 2] = z;
        colors[count] = -1;
        count++;
        return this;
    }
    
    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        return setColor(ARGB.color(alpha, red, green, blue));
    }
    
    @Override
    public VertexConsumer setColor(int color) {
        colors[count - 1] = color;
        return this;
    }
    
    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        int index = (count - 1) * STRIDE;
        vertices[index + 3] = x;
        vertices[index + 4] = y;
        vertices[index + 5] = z;
        return this;
    }
    
    @Override
    public VertexConsumer setUv(float u, float v) {
        return this;
    }
    
    @Override
    public VertexConsumer setUv1(int u, int v) {
        return this;
    }
    
    @Override
    public VertexConsumer setUv2(int u, int v) {
        return this;
    }
    
    @Override
    public VertexConsumer setUv3(float u, float v) {
        return this;
    }
    
    @Override
    public VertexConsumer setLineWidth(float width) {
        return this;
    }
    
}
