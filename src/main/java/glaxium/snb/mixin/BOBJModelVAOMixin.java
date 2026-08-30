package glaxium.snb.mixin;

import glaxium.snb.model.fbx.loaders.FBXCompiledData;
import glaxium.snb.model.fbx.loaders.FBXShapeKeyDelta;
import glaxium.snb.model.fbx.loaders.IShapeKeyHolder;

import mchorse.bbs_mod.bobj.BOBJArmature;
import mchorse.bbs_mod.bobj.BOBJLoader;
import mchorse.bbs_mod.cubic.render.vao.BOBJModelVAO;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;

import org.joml.Matrix4f;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(value = BOBJModelVAO.class, remap = false)
public abstract class BOBJModelVAOMixin implements IShapeKeyHolder
{
    @Shadow public BOBJLoader.CompiledData data;
    @Shadow public BOBJArmature armature;
    @Shadow private int count;

    @Unique
    private ShapeKeys bbsFbx$shapeKeys;

    @Override
    public void bbsFbx$setShapeKeys(ShapeKeys keys)
    {
        this.bbsFbx$shapeKeys = keys;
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
            if (weight == 0F)
            {
                continue;
            }

            FBXShapeKeyDelta delta = fbxData.shapeKeyDeltas.get(entry.getKey());
            if (delta == null)
            {
                continue;
            }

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
