package de.linbei.macro.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.GpuFence;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import de.linbei.macro.MacroModClient;
import de.linbei.macro.render.Marker;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

/**
 * Minecraft 26.3 (renderpearl API, following Skydiao's 26.3 branch): boxes and lines drawn without depth testing, so they show through walls. Port of Skydiao's
 * CustomRenderPipeline / XSDMappableRingBuffer (MIT), which follows the Fabric docs'
 * custom-pipeline example: collect vertices during the frame, upload, draw in one render pass.
 */
public final class WorldMarkers {
    /** This Minecraft version can draw markers. */
    public static final boolean SUPPORTED = true;

    // 26.3 (renderpearl): pipelines are built from shaders + bind groups instead of snippets.
    public static final RenderPipeline FILL = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(MacroModClient.MOD_ID, "pipeline/through_walls_fill"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLE_STRIP)
            .withCull(false)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.empty())
            .build());

    public static final RenderPipeline LINES = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath(MacroModClient.MOD_ID, "pipeline/through_walls_lines"))
            .withVertexShader("core/rendertype_lines")
            .withFragmentShader("core/rendertype_lines")
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH)
            .withPrimitiveTopology(PrimitiveTopology.LINES)
            .withCull(false)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.empty())
            .build());

    private static final float LINE_WIDTH = 3;
    private static final Vector4f COLOR_MODULATOR = new Vector4f(1f, 1f, 1f, 1f);
    private static final Vector3f MODEL_OFFSET = new Vector3f();
    private static final Matrix4f TEXTURE_MATRIX = new Matrix4f();

    private static final Batch fill = new Batch(FILL);
    private static final Batch lines = new Batch(LINES);

    private WorldMarkers() {}

    /**
     * Registers the pipelines (by loading this class) and draws whatever {@code markers} returns
     * at the end of each level render.
     */
    public static void register(Supplier<List<Marker>> markers) {
        LevelRenderEvents.END_MAIN.register(ctx -> render(ctx, markers.get()));
    }

    private static void render(LevelRenderContext ctx, List<Marker> markers) {
        if (markers.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        PoseStack pose = ctx.poseStack();
        if (pose == null || mc.player == null) return;
        Vec3 camera = ctx.levelState().cameraRenderState.pos;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);

        for (Marker m : markers) {
            Entity e = m.entity();
            float r = (m.rgb() >> 16 & 0xFF) / 255f, g = (m.rgb() >> 8 & 0xFF) / 255f, b = (m.rgb() & 0xFF) / 255f;
            Vec3 p = new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
            if (m.smallBox()) {
                box(pose, camera, p.x - 0.51, p.y - 0.01, p.z - 0.51, p.x + 0.51, p.y + 1.01, p.z + 0.51, r, g, b, 1);
            } else {
                AABB bb = e.getBoundingBox();
                double hw = bb.getXsize() / 2, h = bb.getYsize();
                box(pose, camera, p.x - hw, p.y, p.z - hw, p.x + hw, p.y + h, p.z + hw, r, g, b, 1);
            }
            if (m.tracer()) {
                Entity cam = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
                Vec3 from = cam.getPosition(pt).add(cam.getForward()).add(0, cam.getEyeHeight(), 0);
                line(pose, camera, from, p, r, g, b, 1);
            }
        }
        flush();
    }

    // ================================================================== shapes (world coordinates)

    /** Outline + translucent fill (fill alpha is halved, like Skydiao). */
    public static void box(PoseStack pose, Vec3 camera, double x1, double y1, double z1, double x2, double y2, double z2,
                           float r, float g, float b, float a) {
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        filledBox(pose, fill.begin(), (float) x1, (float) y1, (float) z1, (float) x2, (float) y2, (float) z2, r, g, b, a / 2);
        lineBox(pose.last(), lines.begin(), (float) x1, (float) y1, (float) z1, (float) x2, (float) y2, (float) z2, r, g, b, a);
        pose.popPose();
    }

    /** Straight line between two world points. */
    public static void line(PoseStack pose, Vec3 camera, Vec3 from, Vec3 to, float r, float g, float b, float a) {
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        PoseStack.Pose p = pose.last();
        float nx = (float) (to.x - from.x), ny = (float) (to.y - from.y), nz = (float) (to.z - from.z);
        BufferBuilder buf = lines.begin();
        buf.addVertex(p, (float) from.x, (float) from.y, (float) from.z).setColor(r, g, b, a).setNormal(p, nx, ny, nz).setLineWidth(LINE_WIDTH);
        buf.addVertex(p, (float) to.x, (float) to.y, (float) to.z).setColor(r, g, b, a).setNormal(p, nx, ny, nz).setLineWidth(LINE_WIDTH);
        pose.popPose();
    }

    /** Draws everything collected this frame. Call once, at the end of level rendering. */
    public static void flush() {
        Minecraft mc = Minecraft.getInstance();
        fill.draw(mc);
        lines.draw(mc);
    }

    private static void lineBox(PoseStack.Pose p, BufferBuilder buf, float x1, float y1, float z1, float x2, float y2, float z2,
                                float r, float g, float b, float a) {
        // 12 edges, each with its direction as the line normal.
        edge(p, buf, x1, y1, z1, x2, y1, z1, 1, 0, 0, r, g, b, a);
        edge(p, buf, x1, y1, z1, x1, y2, z1, 0, 1, 0, r, g, b, a);
        edge(p, buf, x1, y1, z1, x1, y1, z2, 0, 0, 1, r, g, b, a);
        edge(p, buf, x2, y1, z1, x2, y2, z1, 0, 1, 0, r, g, b, a);
        edge(p, buf, x2, y2, z1, x1, y2, z1, -1, 0, 0, r, g, b, a);
        edge(p, buf, x1, y2, z1, x1, y2, z2, 0, 0, 1, r, g, b, a);
        edge(p, buf, x1, y2, z2, x1, y1, z2, 0, -1, 0, r, g, b, a);
        edge(p, buf, x1, y1, z2, x2, y1, z2, 1, 0, 0, r, g, b, a);
        edge(p, buf, x2, y1, z2, x2, y1, z1, 0, 0, -1, r, g, b, a);
        edge(p, buf, x1, y2, z2, x2, y2, z2, 1, 0, 0, r, g, b, a);
        edge(p, buf, x2, y1, z2, x2, y2, z2, 0, 1, 0, r, g, b, a);
        edge(p, buf, x2, y2, z1, x2, y2, z2, 0, 0, 1, r, g, b, a);
    }

    private static void edge(PoseStack.Pose p, BufferBuilder buf, float ax, float ay, float az, float bx, float by, float bz,
                             float nx, float ny, float nz, float r, float g, float b, float a) {
        buf.addVertex(p, ax, ay, az).setColor(r, g, b, a).setNormal(p, nx, ny, nz).setLineWidth(LINE_WIDTH);
        buf.addVertex(p, bx, by, bz).setColor(r, g, b, a).setNormal(p, nx, ny, nz).setLineWidth(LINE_WIDTH);
    }

    /** One triangle strip covering all six faces (with degenerate joins), as in vanilla's debug renderer. */
    private static void filledBox(PoseStack pose, BufferBuilder buf, float f, float g, float h, float i, float j, float k,
                                  float r, float gr, float b, float a) {
        Matrix4f m = pose.last().pose();
        float[][] v = {
                {f, g, h}, {f, g, h}, {f, g, h}, {f, g, k}, {f, j, h}, {f, j, k}, {f, j, k}, {f, g, k},
                {i, j, k}, {i, g, k}, {i, g, k}, {i, g, h}, {i, j, k}, {i, j, h}, {i, j, h}, {i, g, h},
                {f, j, h}, {f, g, h}, {f, g, h}, {i, g, h}, {f, g, k}, {i, g, k}, {i, g, k}, {f, j, h},
                {f, j, h}, {f, j, k}, {i, j, h}, {i, j, k}, {i, j, k}, {i, j, k},
        };
        for (float[] p : v) buf.addVertex(m, p[0], p[1], p[2]).setColor(r, gr, b, a);
    }

    // ================================================================== GPU plumbing

    private static final class Batch {
        private final RenderPipeline pipeline;
        private final ByteBufferBuilder allocator = new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE);
        private BufferBuilder buffer;
        private RingBuffer vertexBuffer;

        Batch(RenderPipeline pipeline) {
            this.pipeline = pipeline;
        }

        BufferBuilder begin() {
            if (buffer == null) {
                buffer = new BufferBuilder(allocator, pipeline.getPrimitiveTopology(), Objects.requireNonNull(pipeline.getVertexFormatBinding(0)));
            }
            return buffer;
        }

        void draw(Minecraft mc) {
            RenderSystem.assertOnRenderThread();
            if (buffer == null) return;
            try (MeshData mesh = buffer.build()) {
                if (mesh == null) return;
                MeshData.DrawState state = mesh.drawState();
                VertexFormat format = state.format();

                int size = state.vertexCount() * format.getVertexSize();
                if (vertexBuffer == null || vertexBuffer.size() < size) {
                    if (vertexBuffer != null) vertexBuffer.close();
                    vertexBuffer = new RingBuffer(pipeline.getLocation().toString(), size, 10);
                }
                GpuBuffer vertices = vertexBuffer.current();
                try (GpuBufferSlice.MappedView view = vertices.map(false, true)) {
                    MemoryUtil.memCopy(mesh.vertexBuffer(), view.data());
                }

                RenderSystem.AutoStorageIndexBuffer shapeIndices = RenderSystem.getSequentialBuffer(pipeline.getPrimitiveTopology());
                GpuBuffer indices = shapeIndices.getBuffer(state.indexCount());
                GpuBufferSlice transforms = RenderSystem.getDynamicUniforms()
                        .writeTransform(RenderSystem.getModelViewMatrixCopy(), COLOR_MODULATOR, MODEL_OFFSET, TEXTURE_MATRIX);
                try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                        () -> "client_utilities through walls",
                        mc.gameRenderer.mainRenderTarget().getColorTextureView(), Optional.empty(),
                        mc.gameRenderer.mainRenderTarget().getDepthTextureView(), OptionalDouble.empty())) {
                    pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
                    RenderSystem.bindDefaultUniforms(pass);
                    pass.setUniform("DynamicTransforms", transforms);
                    pass.setVertexBuffer(0, vertices.slice());
                    pass.setIndexBuffer(indices, shapeIndices.type());
                    pass.drawIndexed(state.indexCount(), 1, 0, 0, 0);
                }
                vertexBuffer.rotate();
            } finally {
                buffer = null;
            }
        }
    }

    /** A few vertex buffers used in turn, so we never write one the GPU is still reading. */
    private static final class RingBuffer implements AutoCloseable {
        private final GpuBuffer[] buffers;
        private final GpuFence[] fences;
        private final int size;
        private int current;

        RingBuffer(String label, int size, int count) {
            GpuDevice device = RenderSystem.getDevice();
            this.buffers = new GpuBuffer[count];
            this.fences = new GpuFence[count];
            this.size = size;
            for (int i = 0; i < count; i++) {
                int n = i;
                buffers[i] = device.createBuffer(() -> label + " #" + n, GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE, size);
            }
        }

        int size() {
            return size;
        }

        GpuBuffer current() {
            GpuFence f = fences[current];
            if (f != null) {
                f.awaitCompletion(GpuFence.NO_TIMEOUT);
                f.close();
                fences[current] = null;
            }
            return buffers[current];
        }

        void rotate() {
            if (fences[current] != null) fences[current].close();
            fences[current] = RenderSystem.getDevice().createCommandEncoder().createFence();
            current = (current + 1) % buffers.length;
        }

        @Override
        public void close() {
            for (int i = 0; i < buffers.length; i++) {
                buffers[i].close();
                if (fences[i] != null) fences[i].close();
            }
        }
    }
}
