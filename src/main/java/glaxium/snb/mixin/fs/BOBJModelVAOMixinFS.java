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

    @Inject(
            method = {
                "render(Lnet/minecraft/class_4587;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZ)V",
                "render(Lnet/minecraft/client/util/math/MatrixStack;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZ)V",
                "render(Lnet/minecraft/class_4587;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZLmchorse/bbs_mod/utils/colors/Color;)V",
                "render(Lnet/minecraft/client/util/math/MatrixStack;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZLmchorse/bbs_mod/utils/colors/Color;)V"
            },
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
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

    @ModifyVariable(
            method = {
                "render(Lnet/minecraft/class_4587;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZ)V",
                "render(Lnet/minecraft/client/util/math/MatrixStack;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZ)V",
                "render(Lnet/minecraft/class_4587;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZLmchorse/bbs_mod/utils/colors/Color;)V",
                "render(Lnet/minecraft/client/util/math/MatrixStack;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZLmchorse/bbs_mod/utils/colors/Color;)V"
            },
            at = @At("HEAD"),
            ordinal = 0,
            argsOnly = true,
            remap = false,
            require = 0
    )
    private float bbsFbx$tintArmorRed(float value)
    {
        return CurrentEmoticonArmor.tint(bbsFbx$meshName(), 0, value);
    }

    @ModifyVariable(
            method = {
                "render(Lnet/minecraft/class_4587;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZ)V",
                "render(Lnet/minecraft/client/util/math/MatrixStack;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZ)V",
                "render(Lnet/minecraft/class_4587;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZLmchorse/bbs_mod/utils/colors/Color;)V",
                "render(Lnet/minecraft/client/util/math/MatrixStack;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZLmchorse/bbs_mod/utils/colors/Color;)V"
            },
            at = @At("HEAD"),
            ordinal = 1,
            argsOnly = true,
            remap = false,
            require = 0
    )
    private float bbsFbx$tintArmorGreen(float value)
    {
        return CurrentEmoticonArmor.tint(bbsFbx$meshName(), 1, value);
    }

    @ModifyVariable(
            method = {
                "render(Lnet/minecraft/class_4587;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZ)V",
                "render(Lnet/minecraft/client/util/math/MatrixStack;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZ)V",
                "render(Lnet/minecraft/class_4587;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZLmchorse/bbs_mod/utils/colors/Color;)V",
                "render(Lnet/minecraft/client/util/math/MatrixStack;FFFFLmchorse/bbs_mod/ui/framework/elements/utils/StencilMap;IIZLmchorse/bbs_mod/utils/colors/Color;)V"
            },
            at = @At("HEAD"),
            ordinal = 2,
            argsOnly = true,
            remap = false,
            require = 0
    )
    private float bbsFbx$tintArmorBlue(float value)
    {
        return CurrentEmoticonArmor.tint(bbsFbx$meshName(), 2, value);
    }

    private String bbsFbx$meshName()
    {
        return this.data == null || this.data.mesh == null ? null : this.data.mesh.name;
    }
}
