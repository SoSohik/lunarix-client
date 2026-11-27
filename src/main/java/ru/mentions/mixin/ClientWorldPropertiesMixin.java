package ru.mentions.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_638.class_5271;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import ru.mentions.module.impl.render.Atmosphere;
import ru.mentions.module.impl.render.WorldTweaks;

@Environment(EnvType.CLIENT)
@Mixin({class_5271.class})
public abstract class ClientWorldPropertiesMixin {
   @Shadow
   private long field_24438;
   @Shadow
   private long field_24439;

   @ModifyReturnValue(
      method = {"method_217"},
      at = {@At("RETURN")}
   )
   private long hookGetTime(long original) {
      Atmosphere atmo = Atmosphere.get();
      if (atmo != null && atmo.isEnabled() && !atmo.mode.is("Custom")) {
         return switch (atmo.mode.getValue()) {
            case "Dawn" -> 23000L;
            case "Day" -> 6000L;
            case "Sunset" -> 12500L;
            case "Dusk" -> 13500L;
            case "Night" -> 18000L;
            default -> this.field_24439;
         };
      }
      WorldTweaks wt = WorldTweaks.get();
      if (wt != null && wt.isEnabled()) {
         Long atmoTime = wt.getAtmosphereTime();
         if (atmoTime != null) {
            return atmoTime;
         }
         if (wt.timeGroup.getValue()) {
            return (long)(wt.time.getValue() * 1000.0F);
         }
      }
      return this.field_24439;
   }
}
