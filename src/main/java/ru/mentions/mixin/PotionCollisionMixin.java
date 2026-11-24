package ru.mentions.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1686;
import net.minecraft.class_239;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.mentions.utils.potion.PotionTracker;

@Environment(EnvType.CLIENT)
@Mixin({class_1686.class})
public class PotionCollisionMixin {
   @Inject(
      method = {"method_7488"},
      at = {@At("HEAD")}
   )
   private void lunarix$onPotionCollision(class_239 hitResult, CallbackInfo ci) {
      PotionTracker.onPotionCollision((class_1686)(Object)this);
   }
}
