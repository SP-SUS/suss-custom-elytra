package suss.elytra.mixin;

import net.minecraft.client.render.entity.feature.WingsFeatureRenderer;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import suss.elytra.Paint;

/** Плащ обычно заменяет текстуру элитр: при включённой раскраске это отменяется. */
@Mixin(WingsFeatureRenderer.class)
public class WingsMixin {
    @Inject(method = "getTexture", at = @At("HEAD"), cancellable = true)
    private static void susselytra$useOwn(CallbackInfoReturnable<Identifier> cir) {
        if (Paint.enabled) cir.setReturnValue(null);
    }
}
