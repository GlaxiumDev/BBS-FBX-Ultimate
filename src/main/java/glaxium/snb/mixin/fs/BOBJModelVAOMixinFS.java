package glaxium.snb.mixin.fs;

import glaxium.snb.render.CurrentEmoticonArmor;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.bobj.BOBJLoader;
import mchorse.bbs_mod.cubic.render.vao.BOBJModelVAO;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;

import net.minecraft.client.util.math.MatrixStack;

import org.lwjgl.opengl.GL30;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BOBJModelVAO.class, remap = false)
public abstract class BOBJModelVAOMixinFS
{
    @Shadow public BOBJLoader.CompiledData data;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, remap = false)
    private void bbsFbx$hideEmptyArmorSlot(
            MatrixStack stack, float r, float g, float b, float a,
            StencilMap stencilMap, int light, int overlay, boolean isCulling, CallbackInfo info)
    {
        String mesh = bbsFbx$meshName();

        if (CurrentEmoticonArmor.shouldHide(mesh))
        {
            info.cancel();
            return;
        }

        Link armorTexture = CurrentEmoticonArmor.texture(mesh);

        if (armorTexture != null)
        {
            BBSModClient.getTextures().bindTexture(armorTexture);
            GL30.glActiveTexture(GL30.GL_TEXTURE0);
            BBSModClient.getTextures().bind(armorTexture);
        }
    }

    @ModifyVariable(method = "render", at = @At("HEAD"), ordinal = 0, argsOnly = true, remap = false)
    private float bbsFbx$tintArmorRed(float value)
    {
        return CurrentEmoticonArmor.tint(bbsFbx$meshName(), 0, value);
    }

    @ModifyVariable(method = "render", at = @At("HEAD"), ordinal = 1, argsOnly = true, remap = false)
    private float bbsFbx$tintArmorGreen(float value)
    {
        return CurrentEmoticonArmor.tint(bbsFbx$meshName(), 1, value);
    }

    @ModifyVariable(method = "render", at = @At("HEAD"), ordinal = 2, argsOnly = true, remap = false)
    private float bbsFbx$tintArmorBlue(float value)
    {
        return CurrentEmoticonArmor.tint(bbsFbx$meshName(), 2, value);
    }

    @org.spongepowered.asm.mixin.injection.Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lmchorse/bbs_mod/client/BBSShaders;getModelLayer(Lmchorse/bbs_mod/client/BBSShaders$ModelVariant;Lnet/minecraft/util/Identifier;)Lnet/minecraft/client/render/RenderLayer;"
            ),
            remap = false
    )
    private net.minecraft.client.render.RenderLayer bbsFbx$redirectPreviewLayer(
            mchorse.bbs_mod.client.BBSShaders.ModelVariant variant,
            net.minecraft.util.Identifier defaultTexture)
    {
        return mchorse.bbs_mod.client.BBSShaders.getBoundModelLayer(variant);
    }

    private String bbsFbx$meshName()
    {
        return this.data == null || this.data.mesh == null ? null : this.data.mesh.name;
    }
}
