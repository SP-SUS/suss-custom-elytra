package suss.elytra.mixin;

import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.ElytraEntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Даёт правому крылу свой участок текстуры (64x64 вместо 64x32). */
@Mixin(ElytraEntityModel.class)
public class ModelMixin {
    @Inject(method = "getTexturedModelData", at = @At("HEAD"), cancellable = true)
    private static void susselytra$separateWings(CallbackInfoReturnable<TexturedModelData> cir) {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();
        Dilation dilation = new Dilation(1.0F);
        float angle = (float) (Math.PI / 12);
        root.addChild("left_wing", ModelPartBuilder.create().uv(22, 0).cuboid(-10, 0, 0, 10, 20, 2, dilation),
                ModelTransform.of(5, 0, 0, angle, 0, -angle));
        root.addChild("right_wing", ModelPartBuilder.create().uv(22, 32).cuboid(0, 0, 0, 10, 20, 2, dilation),
                ModelTransform.of(-5, 0, 0, angle, 0, angle));
        cir.setReturnValue(TexturedModelData.of(data, 64, 64));
    }
}
