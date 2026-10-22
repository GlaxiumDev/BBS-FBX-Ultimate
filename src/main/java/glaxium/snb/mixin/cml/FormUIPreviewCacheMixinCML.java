package glaxium.snb.mixin.cml;

import glaxium.snb.render.PreviewFrameBudget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps CML morph-menu thumbnails from hard-freezing the render thread.
 *
 * <p>CML's own fill budget is 96/28&nbsp;ms. Opening the morph menu with many
 * FBX/glTF cards was priority-queuing every model and baking several full
 * FBO previews per frame — long enough that the mouse and Alt+F4 appear
 * dead. This gates fills to one per frame and stops priority queuing from
 * {@code isPreviewReady}.</p>
 */
@Mixin(targets = "mchorse.bbs_mod.forms.FormUIPreviewCache", remap = false)
public abstract class FormUIPreviewCacheMixinCML
{
    @Inject(method = "thisBeginFill", at = @At("HEAD"), cancellable = true, remap = false)
    private static void bbsFbx$limitPreviewFills(CallbackInfoReturnable<Boolean> ci)
    {
        ci.setReturnValue(PreviewFrameBudget.tryFill());
    }

    /**
     * Do not {@code addFirst} every visible morph onto the loader queue —
     * opening the menu was re-prioritizing dozens of FBX/glTF loads at once.
     */
    @ModifyArg(method = "isPreviewReady",
            at = @At(value = "INVOKE",
                    target = "Lmchorse/bbs_mod/cubic/model/ModelManager;getModel(Ljava/lang/String;Z)Lmchorse/bbs_mod/cubic/ModelInstance;"),
            index = 1,
            remap = false)
    private static boolean bbsFbx$noPriorityQueue(boolean request)
    {
        return false;
    }
}
