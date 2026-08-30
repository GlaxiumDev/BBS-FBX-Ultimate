package glaxium.snb.model.blockbuster;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import glaxium.snb.render.CurrentModelTexture;
import glaxium.snb.render.MaterialTextureDelegate;
import glaxium.snb.render.TextureBindRestore;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.client.render.picker.BBSPickerRenderer;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.render.vao.ModelVAORenderer;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.graphics.ModelPreviewRenderer;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.obj.MeshOBJ;
import mchorse.bbs_mod.obj.MeshesOBJ;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL30;

import java.util.List;

/** Renderer which applies Blockbuster's native limb graph and coordinate math. */
public final class LegacyBBRenderer
{
    private static final float PIXEL = 1F / 16F;
    private LegacyBBRenderer() {}

    public static void render(
            LegacyBBModel model,
            MatrixStack matrices,
            Color color,
            int light,
            int overlay,
            StencilMap stencil)
    {
        if (stencil != null)
        {
            if (stencil.objectIndex == 7)
            {
                stencil.objectIndex = 8;
            }
            BBSPickerRenderer.setTarget(stencil.objectIndex);
        }

        TextureBindRestore.Snapshot textureSnapshot = TextureBindRestore.capture();

        try
        {
            Link selectedTexture = CurrentModelTexture.current();
            if (selectedTexture == null)
            {
                selectedTexture = model.defaultTexture();
            }

            if (selectedTexture != null)
            {
                bindSampler0(selectedTexture);
            }

            matrices.push();
            try
            {
                applyOuterTransform(matrices);

                DrawContext context = new DrawContext(model, matrices, color, light, overlay, stencil, selectedTexture);

                for (String root : model.roots)
                {
                    renderNode(context, root, true);
                }

                context.flushQuads();
            }
            finally
            {
                matrices.pop();
            }
        }
        finally
        {
            TextureBindRestore.restore(textureSnapshot);
        }
    }

    private static void renderNode(
            DrawContext context, String name, boolean root)
    {
        ModelGroup group = context.model.group(name);
        BlockbusterModelLoader.LegacyLimb limb = context.model.data.limbs.get(name);
        if (group == null || limb == null) return;

        context.matrices.push();
        applyTransform(context.matrices, group, root);

        if (group.visible && limb.opacity > 0F)
        {
            int effectiveLight = limb.lighting
                    ? context.light
                    : (context.light & 0xffff0000) | LightmapTextureManager.MAX_BLOCK_LIGHT_COORDINATE;
            if (context.stencil != null)
            {
                effectiveLight = context.stencil.increment ? context.model.pickerIndex(name) : 0;
            }
            float alpha = context.color.a * limb.opacity;
            MeshesOBJ meshes = context.model.objMeshes.get(name);

            if (meshes != null)
            {
                for (int meshIndex = 0; meshIndex < meshes.meshes.size(); meshIndex++)
                {
                    MeshOBJ mesh = meshes.meshes.get(meshIndex);
                    Link link = context.currentTexture;

                    if (mesh.material != null)
                    {
                        Link materialTexture = MaterialTextureDelegate.resolveMaterialTexture(context.model, mesh.material.name);
                        if (materialTexture != null) link = materialTexture;
                    }

                    context.drawTriangles(mesh, link, context.matrices, limb,
                            context.color.r, context.color.g, context.color.b, alpha, effectiveLight, context.overlay);
                }
            }
            else
            {
                context.ensureQuadsBuffer(context.currentTexture);
                if (!limb.is3D || !LegacyBBExtruder.render(context.quadsBuffer, context.model, name, limb, context.currentTexture,
                        context.matrices, context.color.r, context.color.g, context.color.b, alpha, effectiveLight, context.overlay))
                {
                    renderCube(context.quadsBuffer, context.model, limb, context.matrices,
                            context.color.r, context.color.g, context.color.b, alpha, effectiveLight, context.overlay);
                }
            }
        }

        for (String child : context.model.children.getOrDefault(name, List.of()))
        {
            renderNode(context, child, false);
        }

        context.matrices.pop();
    }

    /** BB 2.7 transform: translate, then rotate Z/Y/X, then scale. */
    static void applyTransform(MatrixStack matrices, ModelGroup group, boolean root)
    {
        Vector3f t = group.current.translate;
        Vector3f r = group.current.rotate;

        matrices.translate(t.x * PIXEL, (root ? -t.y + 24F : -t.y) * PIXEL, t.z * PIXEL);
        if (r.z != 0F) matrices.multiply(new Quaternionf().rotationZ((float) Math.toRadians(r.z)));
        if (r.y != 0F) matrices.multiply(new Quaternionf().rotationY((float) Math.toRadians(-r.y)));
        if (r.x != 0F) matrices.multiply(new Quaternionf().rotationX((float) Math.toRadians(-r.x)));
        matrices.scale(group.current.scale.x, group.current.scale.y, group.current.scale.z);
    }

    private static void renderCube(
            BufferBuilder buffer,
            LegacyBBModel model, BlockbusterModelLoader.LegacyLimb limb,
            MatrixStack matrices,
            float red, float green, float blue, float alpha, int light, int overlay)
    {
        float w = limb.size.x;
        float h = limb.size.y;
        float d = limb.size.z;
        float x0 = -(1F - limb.anchor.x) * w - limb.sizeOffset;
        float y0 = -limb.anchor.y * h - limb.sizeOffset;
        float z0 = -limb.anchor.z * d - limb.sizeOffset;
        float x1 = x0 + w + limb.sizeOffset * 2F;
        float y1 = y0 + h + limb.sizeOffset * 2F;
        float z1 = z0 + d + limb.sizeOffset * 2F;

        if (limb.mirror)
        {
            float swap = x0;
            x0 = x1;
            x1 = swap;
        }

        float[][] p = {
                {x0,y0,z0},{x1,y0,z0},{x1,y1,z0},{x0,y1,z0},
                {x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}
        };
        int[][] faces = {{5,1,2,6},{0,4,7,3},{5,4,0,1},{2,3,7,6},{1,0,3,2},{4,5,6,7}};
        float u = limb.texture.x;
        float v = limb.texture.y;
        float[][] rect = {
                {u+d+w,v+d,u+d+w+d,v+d+h},{u,v+d,u+d,v+d+h},
                {u+d,v,u+d+w,v+d},{u+d+w,v+d,u+d+w+w,v},
                {u+d,v+d,u+d+w,v+d+h},{u+d+w+d,v+d,u+d+w+d+w,v+d+h}
        };

        float[][] cubeNormals = {
                {-1F, 0F, 0F},
                {1F, 0F, 0F},
                {0F, 1F, 0F},
                {0F, -1F, 0F},
                {0F, 0F, 1F},
                {0F, 0F, -1F}
        };

        for (int f = 0; f < 6; f++)
        {
            int[] indices = faces[f].clone();
            if (limb.mirror)
            {
                for (int i = 0; i < 2; i++)
                {
                    int swap = indices[i]; indices[i] = indices[3 - i]; indices[3 - i] = swap;
                }
            }

            float[] normal = cubeNormals[f];
            float u1 = rect[f][0] / model.data.texture.x;
            float v1 = rect[f][1] / model.data.texture.y;
            float u2 = rect[f][2] / model.data.texture.x;
            float v2 = rect[f][3] / model.data.texture.y;
            float[][] uv = {{u2,v1},{u1,v1},{u1,v2},{u2,v2}};

            for (int i = 0; i < 4; i++)
            {
                float[] point = p[indices[i]];
                vertex(buffer, matrices, point[0] * PIXEL, point[1] * PIXEL, point[2] * PIXEL,
                        uv[i][0], uv[i][1], normal[0], normal[1], normal[2], red, green, blue, alpha, light, overlay);
            }
        }
    }

    private static final class DrawContext
    {
        final LegacyBBModel model;
        final MatrixStack matrices;
        final Color color;
        final int light;
        final int overlay;
        final StencilMap stencil;
        Link currentTexture;
        BufferBuilder quadsBuffer;

        DrawContext(LegacyBBModel model, MatrixStack matrices, Color color, int light, int overlay, StencilMap stencil, Link initialTexture)
        {
            this.model = model;
            this.matrices = matrices;
            this.color = color;
            this.light = light;
            this.overlay = overlay;
            this.stencil = stencil;
            this.currentTexture = initialTexture;
            this.quadsBuffer = begin(VertexFormat.DrawMode.QUADS);
        }

        void ensureQuadsBuffer(Link texture)
        {
            if (this.currentTexture != texture)
            {
                flushQuads();
                this.currentTexture = texture;
                if (texture != null)
                {
                    bindSampler0(texture);
                }
                this.quadsBuffer = begin(VertexFormat.DrawMode.QUADS);
            }
            else if (this.quadsBuffer == null)
            {
                this.quadsBuffer = begin(VertexFormat.DrawMode.QUADS);
            }
        }

        void flushQuads()
        {
            if (this.quadsBuffer != null)
            {
                BuiltBuffer built = this.quadsBuffer.endNullable();
                this.quadsBuffer = null;
                if (built != null)
                {
                    submitBuffer(built, this.matrices, this.stencil, this.color.a);
                }
            }
        }

        void drawTriangles(MeshOBJ mesh, Link texture, MatrixStack matrices, BlockbusterModelLoader.LegacyLimb limb, float red, float green, float blue, float alpha, int light, int overlay)
        {
            flushQuads();
            if (texture != null)
            {
                bindSampler0(texture);
            }

            BufferBuilder buffer = begin(VertexFormat.DrawMode.TRIANGLES);
            int vertices = mesh.posData.length / 3;

            for (int i = 0; i < vertices; i++)
            {
                float px = mesh.posData[i * 3];
                float py = mesh.posData[i * 3 + 1];
                float pz = mesh.posData[i * 3 + 2];
                float nx = mesh.normData.length >= i * 3 + 3 ? mesh.normData[i * 3] : 0F;
                float ny = mesh.normData.length >= i * 3 + 3 ? mesh.normData[i * 3 + 1] : 1F;
                float nz = mesh.normData.length >= i * 3 + 3 ? mesh.normData[i * 3 + 2] : 0F;
                float x = px - limb.origin.x;
                float y = -py + limb.origin.y;
                float z = pz - limb.origin.z;
                if (!this.model.data.legacyObj)
                {
                    x = -px + limb.origin.x;
                    nx = -nx;
                }

                float tu = mesh.texData.length >= i * 2 + 2 ? mesh.texData[i * 2] : 0F;
                float tv = mesh.texData.length >= i * 2 + 2 ? mesh.texData[i * 2 + 1] : 0F;
                vertex(buffer, matrices, x, y, z, tu, tv,
                        nx, ny, nz, red, green, blue, alpha, light, overlay);
            }

            BuiltBuffer built = buffer.endNullable();
            if (built != null)
            {
                submitBuffer(built, matrices, this.stencil, alpha);
            }

            if (this.currentTexture != null)
            {
                bindSampler0(this.currentTexture);
            }
        }
    }

    static BufferBuilder begin(VertexFormat.DrawMode mode)
    {
        return Tessellator.getInstance().begin(mode, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
    }

    private static void bindSampler0(Link texture)
    {
        if (texture != null)
        {
            BBSModClient.getTextures().bindTexture(texture);
            GL30.glActiveTexture(GL30.GL_TEXTURE0);
            BBSModClient.getTextures().bind(texture);
        }
    }

    static void submitBuffer(BuiltBuffer built, MatrixStack matrices, StencilMap stencil, float alpha)
    {
        if (stencil != null)
        {
            BBSPickerRenderer.draw(BBSShaders.getPickerModelsProgram(), built, RenderSystem.getModelViewMatrix());
        }
        else if (ModelPreviewRenderer.ACTIVE && ModelPreviewRenderer.TEXTURE != null)
        {
            RenderLayer layer = BBSShaders.getModelLayer(BBSShaders.ModelVariant.SINGLE.withCull(true), ModelPreviewRenderer.TEXTURE);
            layer.draw(built);
        }
        else
        {
            BBSShaders.ModelVariant variant = new BBSShaders.ModelVariant(0, true, true);
            Texture texture = BBSModClient.getTextures().getLastBound();
            Matrix4f view = ModelVAORenderer.captureModelView(matrices);
            Vector3f translation = view.getTranslation(new Vector3f());
            FormTranslucentQueue.submit(built, variant, texture, alpha, stencil, translation);
        }
    }

    static void vertex(
            BufferBuilder buffer, MatrixStack matrices,
            float x, float y, float z, float u, float v, float nx, float ny, float nz,
            float red, float green, float blue, float alpha, int light, int overlay)
    {
        Matrix4f position = matrices.peek().getPositionMatrix();
        Matrix3f normal = matrices.peek().getNormalMatrix();

        Vector4f v4 = new Vector4f(x, y, z, 1.0F);
        position.transform(v4);

        Vector3f v3 = new Vector3f(-nx, -ny, nz);
        normal.transform(v3);

        buffer.vertex(v4.x, v4.y, v4.z)
                .color(red, green, blue, alpha)
                .texture(u, v)
                .overlay(overlay)
                .light(light)
                .normal(v3.x, v3.y, v3.z);
    }

    private static float[] normal(float[] a, float[] b, float[] c)
    {
        Vector3f one = new Vector3f(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
        Vector3f two = new Vector3f(c[0] - b[0], c[1] - b[1], c[2] - b[2]);
        Vector3f normal = two.cross(one).normalize();
        return new float[] {normal.x, normal.y, normal.z};
    }

    public static void captureMatrices(LegacyBBModel model, MatrixCache cache)
    {
        MatrixStack matrices = new MatrixStack();
        applyOuterTransform(matrices);
        for (String root : model.roots) captureNode(model, root, matrices, cache, true);
    }

    private static void applyOuterTransform(MatrixStack matrices)
    {
        matrices.scale(-1F, -1F, 1F);
        matrices.translate(0F, -1.501F, 0F);
    }

    private static void captureNode(LegacyBBModel model, String name, MatrixStack matrices, MatrixCache cache, boolean root)
    {
        ModelGroup group = model.group(name);
        if (group == null) return;
        matrices.push();
        applyTransform(matrices, group, root);

        Matrix4f current = new Matrix4f(matrices.peek().getPositionMatrix());
        cache.put(name, current, new Matrix4f(current));

        for (String child : model.children.getOrDefault(name, List.of()))
        {
            captureNode(model, child, matrices, cache, false);
        }
        matrices.pop();
    }
}
