package glaxium.snb.mixin.fs;

import glaxium.snb.model.fbx.loaders.IFormMaterialTextureHolder;
import glaxium.snb.mixin.FormRendererAccessor;
import glaxium.snb.render.CurrentMaterialTextureOverrides;
import glaxium.snb.render.CurrentEmoticonArmor;
import glaxium.snb.render.CurrentModelTexture;
import glaxium.snb.compat.ModelInstanceCompat;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.utils.colors.Color;

import net.minecraft.client.util.math.MatrixStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ModelFormRenderer.class, remap = false)
public abstract class ModelFormRendererMixinFS
{
    @Inject(method = "renderModel", at = @At("HEAD"), remap = false)
    private void bbsFbx$pushMaterialOverrides(
            IEntity target, MatrixStack stack, ModelInstance model,
            int light, int overlay, Color color, Color ambient, boolean additive, boolean ui,
            StencilMap stencilMap, float transition, MatrixStack poseStack,
            CallbackInfo info)
    {
        CurrentEmoticonArmor.push(target, model, !ui);
        Form form = ((FormRendererAccessor) (Object) this).bbsFbx$getForm();

        if (form instanceof ModelForm modelForm)
        {
            CurrentMaterialTextureOverrides.push(((IFormMaterialTextureHolder) modelForm).bbsFbx$getMaterialTextureOverrides());
            CurrentModelTexture.push(modelForm.texture.get() == null ? ModelInstanceCompat.getTexture(model) : modelForm.texture.get());
        }
        else
        {
            CurrentMaterialTextureOverrides.push(null);
            CurrentModelTexture.push(ModelInstanceCompat.getTexture(model));
        }
    }

    @Inject(method = "renderModel", at = @At("RETURN"), remap = false)
    private void bbsFbx$popMaterialOverrides(
            IEntity target, MatrixStack stack, ModelInstance model,
            int light, int overlay, Color color, Color ambient, boolean additive, boolean ui,
            StencilMap stencilMap, float transition, MatrixStack poseStack,
            CallbackInfo info)
    {
        CurrentMaterialTextureOverrides.pop();
        CurrentModelTexture.pop();
        CurrentEmoticonArmor.pop();
    }

    @Inject(method = "renderUIPreview", at = @At("HEAD"), remap = false)
    private void bbsFbx$ensurePreviewTexture(
            MatrixStack stack, float x, float y, int w, int h, int color, int overlay, CallbackInfo ci)
    {
        Form form = ((FormRendererAccessor) (Object) this).bbsFbx$getForm();
        if (form instanceof ModelForm modelForm)
        {
            ModelInstance model = ModelFormRenderer.getModel(modelForm);
            if (model != null && model.getTexture() == null && modelForm.texture.get() == null)
            {
                if (!model.materialTextures.isEmpty())
                {
                    model.baseTexture = model.materialTextures.values().iterator().next();
                }
                else
                {
                    model.baseTexture = mchorse.bbs_mod.resources.Link.bbs("textures/default_skin.png");
                }
            }
        }
    }
}
