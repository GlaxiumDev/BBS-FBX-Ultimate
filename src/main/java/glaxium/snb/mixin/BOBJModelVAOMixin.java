package glaxium.snb.mixin;

import glaxium.snb.model.fbx.loaders.FBXCompiledData;
import glaxium.snb.model.fbx.loaders.FBXShapeKeyDelta;
import glaxium.snb.model.fbx.loaders.IShapeKeyHolder;
import mchorse.bbs_mod.bobj.BOBJArmature;
import mchorse.bbs_mod.bobj.BOBJLoader;
import mchorse.bbs_mod.cubic.render.vao.BOBJModelVAO;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;
import java.util.Map;

@Mixin(value = BOBJModelVAO.class, remap = false)
public abstract class BOBJModelVAOMixin implements IShapeKeyHolder
{
    @Shadow public BOBJLoader.CompiledData data;
    @Shadow public BOBJArmature armature;
    @Shadow private int count;
    @Shadow private float[] tmpVertices;
    @Shadow private float[] tmpNormals;
    @Shadow private int[] tmpLight;
    @Shadow protected abstract void processData(float[] vertices, float[] normals, Matrix4f[] matrices);

    @Unique private ShapeKeys bbsFbx$shapeKeys;
    @Unique private int bbsFbx$lastShapeKeyHash = 0;
    @Unique private boolean bbsFbx$staticInitialized = false;
    @Unique private Matrix4f[] bbsFbx$cachedMatrices;
    @Unique private boolean bbsFbx$lastIncrement = false;
    @Unique private boolean bbsFbx$lastHadStencil = false;

    /* Reusable vectors for fast skinning - prevents allocating 400,000 objects per second */
    @Unique private static final Vector4f bbsFbx$v4 = new Vector4f();
    @Unique private static final Vector4f bbsFbx$accPos = new Vector4f();
    @Unique private static final Vector3f bbsFbx$v3 = new Vector3f();
    @Unique private static final Vector3f bbsFbx$accNorm = new Vector3f();

    @Override
    public void bbsFbx$setShapeKeys(ShapeKeys keys)
    {
        this.bbsFbx$shapeKeys = keys;
    }

    @Inject(method = "updateMesh(Lmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;[Lorg/joml/Matrix4f;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void bbsFbx$optimizedUpdateMesh(StencilMap stencilMap, Matrix4f[] matrices, CallbackInfo ci)
    {
        int shapeKeyHash = this.bbsFbx$shapeKeys == null ? 0 : this.bbsFbx$shapeKeys.shapeKeys.hashCode();
        boolean shapeKeysChanged = shapeKeyHash != this.bbsFbx$lastShapeKeyHash;
        boolean hasStencil = stencilMap != null;
        boolean stencilChanged = (hasStencil != this.bbsFbx$lastHadStencil) || (hasStencil && stencilMap.increment != this.bbsFbx$lastIncrement);

        boolean hasArmature = this.armature != null && this.armature.bones != null && !this.armature.bones.isEmpty() && matrices != null && matrices.length > 0;

        if (!hasArmature)
        {
            if (!this.bbsFbx$staticInitialized || shapeKeysChanged)
            {
                System.arraycopy(this.data.posData, 0, this.tmpVertices, 0, this.count * 3);
                System.arraycopy(this.data.normData, 0, this.tmpNormals, 0, this.count * 3);
                this.processData(this.tmpVertices, this.tmpNormals, matrices);
                this.bbsFbx$staticInitialized = true;
                this.bbsFbx$lastShapeKeyHash = shapeKeyHash;
            }

            if (hasStencil)
            {
                Arrays.fill(this.tmpLight, 0);
            }

            this.bbsFbx$lastHadStencil = hasStencil;
            this.bbsFbx$lastIncrement = hasStencil && stencilMap.increment;
            ci.cancel();
            return;
        }

        // Fast pose caching check for armature models
        boolean matricesChanged = bbsFbx$matricesChanged(matrices);
        if (!matricesChanged && !shapeKeysChanged && !stencilChanged && this.bbsFbx$staticInitialized)
        {
            ci.cancel();
            return;
        }

        // Perform fast skinning
        float[] posData = this.data.posData;
        float[] normData = this.data.normData;
        float[] weightData = this.data.weightData;
        int[] boneIndexData = this.data.boneIndexData;

        synchronized (bbsFbx$v4)
        {
            for (int i = 0; i < this.count; i++)
            {
                bbsFbx$accPos.set(0, 0, 0, 0);
                bbsFbx$accNorm.set(0, 0, 0);

                int maxBone = -1;
                float maxWeight = -1.0F;

                int i4 = i * 4;
                int i3 = i * 3;

                float px = posData[i3];
                float py = posData[i3 + 1];
                float pz = posData[i3 + 2];

                float nx = normData[i3];
                float ny = normData[i3 + 1];
                float nz = normData[i3 + 2];

                for (int j = 0; j < 4; j++)
                {
                    float weight = weightData[i4 + j];
                    if (weight <= 0.0F) continue;

                    int boneIndex = boneIndexData[i4 + j];
                    if (boneIndex < 0 || boneIndex >= matrices.length || matrices[boneIndex] == null) continue;

                    Matrix4f boneMat = matrices[boneIndex];

                    bbsFbx$v4.set(px, py, pz, 1.0F);
                    boneMat.transform(bbsFbx$v4);

                    bbsFbx$accPos.x += bbsFbx$v4.x * weight;
                    bbsFbx$accPos.y += bbsFbx$v4.y * weight;
                    bbsFbx$accPos.z += bbsFbx$v4.z * weight;

                    bbsFbx$v3.set(nx, ny, nz);
                    boneMat.transformDirection(bbsFbx$v3);

                    bbsFbx$accNorm.x += bbsFbx$v3.x * weight;
                    bbsFbx$accNorm.y += bbsFbx$v3.y * weight;
                    bbsFbx$accNorm.z += bbsFbx$v3.z * weight;

                    if (weight > maxWeight)
                    {
                        maxWeight = weight;
                        maxBone = boneIndex;
                    }
                }

                this.tmpVertices[i3] = bbsFbx$accPos.x;
                this.tmpVertices[i3 + 1] = bbsFbx$accPos.y;
                this.tmpVertices[i3 + 2] = bbsFbx$accPos.z;

                this.tmpNormals[i3] = bbsFbx$accNorm.x;
                this.tmpNormals[i3 + 1] = bbsFbx$accNorm.y;
                this.tmpNormals[i3 + 2] = bbsFbx$accNorm.z;

                if (hasStencil)
                {
                    this.tmpLight[i * 2] = stencilMap.increment ? Math.max(0, maxBone) : 0;
                    this.tmpLight[i * 2 + 1] = 0;
                }
            }
        }

        this.processData(this.tmpVertices, this.tmpNormals, matrices);

        this.bbsFbx$staticInitialized = true;
        this.bbsFbx$lastShapeKeyHash = shapeKeyHash;
        this.bbsFbx$lastHadStencil = hasStencil;
        this.bbsFbx$lastIncrement = hasStencil && stencilMap.increment;
        this.bbsFbx$storeMatrices(matrices);
        ci.cancel();
    }

    @Unique
    private boolean bbsFbx$matricesChanged(Matrix4f[] matrices)
    {
        if (this.bbsFbx$cachedMatrices == null || matrices == null || this.bbsFbx$cachedMatrices.length != matrices.length)
        {
            return true;
        }

        for (int i = 0; i < matrices.length; i++)
        {
            Matrix4f m1 = this.bbsFbx$cachedMatrices[i];
            Matrix4f m2 = matrices[i];
            if (m1 == null || m2 == null)
            {
                if (m1 != m2) return true;
            }
            else if (!m1.equals(m2))
            {
                return true;
            }
        }
        return false;
    }

    @Unique
    private void bbsFbx$storeMatrices(Matrix4f[] matrices)
    {
        if (matrices == null)
        {
            this.bbsFbx$cachedMatrices = null;
            return;
        }

        if (this.bbsFbx$cachedMatrices == null || this.bbsFbx$cachedMatrices.length != matrices.length)
        {
            this.bbsFbx$cachedMatrices = new Matrix4f[matrices.length];
            for (int i = 0; i < matrices.length; i++)
            {
                this.bbsFbx$cachedMatrices[i] = matrices[i] == null ? null : new Matrix4f(matrices[i]);
            }
        }
        else
        {
            for (int i = 0; i < matrices.length; i++)
            {
                if (matrices[i] != null)
                {
                    if (this.bbsFbx$cachedMatrices[i] == null) this.bbsFbx$cachedMatrices[i] = new Matrix4f(matrices[i]);
                    else this.bbsFbx$cachedMatrices[i].set(matrices[i]);
                }
                else
                {
                    this.bbsFbx$cachedMatrices[i] = null;
                }
            }
        }
    }

    @Inject(method = "processData", at = @At("HEAD"), remap = false)
    private void bbsFbx$processShapeKeys(float[] vertices, float[] normals, Matrix4f[] matrices, CallbackInfo ci)
    {
        if (this.bbsFbx$shapeKeys == null || !(this.data instanceof FBXCompiledData fbxData)
                || fbxData.shapeKeyDeltas == null || fbxData.shapeKeyDeltas.isEmpty())
        {
            return;
        }

        for (Map.Entry<String, Float> entry : this.bbsFbx$shapeKeys.shapeKeys.entrySet())
        {
            float weight = entry.getValue();
            if (weight == 0F) continue;

            FBXShapeKeyDelta delta = fbxData.shapeKeyDeltas.get(entry.getKey());
            if (delta == null) continue;

            int[] positionIndices = delta.positionIndices;
            float[] positionDeltas = delta.positionDeltas;

            if (positionIndices != null && positionDeltas != null)
            {
                for (int i = 0; i < positionIndices.length; i++)
                {
                    int idx = positionIndices[i];
                    if (idx >= 0 && idx < vertices.length)
                    {
                        vertices[idx] += weight * positionDeltas[i];
                    }
                }
            }

            int[] normalIndices = delta.normalIndices;
            float[] normalDeltas = delta.normalDeltas;

            if (normalIndices != null && normalDeltas != null)
            {
                for (int i = 0; i < normalIndices.length; i++)
                {
                    int idx = normalIndices[i];
                    if (idx >= 0 && idx < normals.length)
                    {
                        normals[idx] += weight * normalDeltas[i];
                    }
                }
            }
        }
    }
}
