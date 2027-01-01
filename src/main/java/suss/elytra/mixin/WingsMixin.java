package suss.elytra.mixin;

import net.minecraft.client.render.entity.feature.ElytraFeatureRenderer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Текстуры плащей не подходят под новую развёртку, поэтому всегда берётся наша. */
@Mixin(ElytraFeatureRenderer.class)
public class WingsMixin {
    @Inject(method = "getTexture", at = @At("HEAD"), cancellable = true)
    private static void susselytra$useOwn(CallbackInfoReturnable<Identifier> cir) {
        cir.setReturnValue(null);
    }
}
