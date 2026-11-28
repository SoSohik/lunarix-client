package ru.mentions.mixin;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_10042;
import net.minecraft.class_11659;
import net.minecraft.class_12075;
import net.minecraft.class_1294;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_1921;
import net.minecraft.class_4587;
import net.minecraft.class_583;
import net.minecraft.class_922;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.mentions.Client;
import ru.mentions.module.impl.pasted.ShowInvisibleSystem;
import ru.mentions.module.impl.render.HitColor;
import ru.mentions.module.impl.render.Poprygunchik;
import ru.mentions.module.impl.render.SpinBot;
import ru.mentions.window.DualWindowService;

@Environment(EnvType.CLIENT)
@Mixin({class_922.class})
public abstract class LivingEntityRendererScaleMixin {
   @Shadow
   protected class_583<? super class_10042> field_4737;

   @Shadow
   protected abstract class_1921 method_24302(class_10042 state, boolean showBody, boolean translucent, boolean showOutline);

   @Unique
   private static class_10042 spinBot$localPlayerState;
   @Unique
   private static final Map<class_10042, Float> hitColor$fades = Collections.synchronizedMap(new WeakHashMap<>());

   @Inject(
      method = {"method_4054"},
      at = {@At("HEAD")},
      require = 0
   )
   private void mentionSquashStretch(class_10042 state, class_4587 matrices, class_11659 queue, class_12075 cameraRenderState, CallbackInfo ci) {
      if (!DualWindowService.isCleanPass()) {
         Poprygunchik module = Client.get().moduleManager().get(Poprygunchik.class);
         if (module != null) {
            module.applySquash(state, matrices);
         }
         if (SpinBot.isSpinActive() && state == spinBot$localPlayerState) {
            matrices.method_22907(net.minecraft.class_7833.field_40716.rotationDegrees(SpinBot.getSpinYaw()));
         }
      }
   }

   @Inject(
      method = {"method_62355"},
      at = {@At("RETURN")},
      require = 0
   )
   private void showInvis$updateRenderState(class_1309 entity, class_10042 state, float tickDelta, CallbackInfo ci) {
      net.minecraft.class_310 mc = net.minecraft.class_310.method_1551();
      if (mc != null && entity == mc.field_1724 && !mc.field_1690.method_31044().method_31034()) {
         spinBot$localPlayerState = state;
      } else if (spinBot$localPlayerState == state) {
         spinBot$localPlayerState = null;
      }

      HitColor hitColor = HitColor.get();
      if (hitColor != null && hitColor.isEnabled()) {
         float fade = hitColor.getFade(entity);
         if (fade > 0.01F) {
            hitColor$fades.put(state, fade);
         } else {
            hitColor$fades.remove(state);
         }
      } else {
         hitColor$fades.remove(state);
      }
      ShowInvisibleSystem sis = ShowInvisibleSystem.getInstance();
      if (sis != null && sis.isEnabled()) {
         if (sis.onlyPlayers.getValue() && !(entity instanceof class_1657)) {
            return;
         }

         boolean isInvis = entity.method_5767() || entity.method_6059(class_1294.field_5914);
         if (isInvis && sis.renderModel.getValue()) {
            if (sis.mode.is("Полупрозрачный")) {
               state.field_53333 = true;
               state.field_53461 = true;
            } else {
               state.field_53333 = false;
               state.field_53461 = false;
            }
         }
      }
   }

   @Inject(
      method = {"method_62484"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private void hitColor$mixColor(class_10042 state, CallbackInfoReturnable<Integer> cir) {
      if (DualWindowService.isCleanPass()) {
         return;
      }
      HitColor hitColor = HitColor.get();
      if (hitColor == null || !hitColor.useFill()) {
         return;
      }
      Float fade = hitColor$fades.get(state);
      if (fade == null || fade <= 0.01F) {
         return;
      }
      float t = Math.min(1.0F, hitColor.fillAlpha.getValue().floatValue() * fade);
      int base = cir.getReturnValue();
      int target = hitColor.getFillColorRgb();
      int a = (base >>> 24) & 0xFF;
      int br = (base >>> 16) & 0xFF;
      int bg = (base >>> 8) & 0xFF;
      int bb = base & 0xFF;
      int tr = (target >>> 16) & 0xFF;
      int tg = (target >>> 8) & 0xFF;
      int tb = target & 0xFF;
      int r = Math.round(br + (tr - br) * t);
      int g = Math.round(bg + (tg - bg) * t);
      int b = Math.round(bb + (tb - bb) * t);
      cir.setReturnValue((a << 24) | (r << 16) | (g << 8) | b);
   }

   @Inject(
      method = {"method_23622"},
      at = {@At("RETURN")},
      cancellable = true,
      require = 0
   )
   private static void hitColor$stripHurtOverlay(class_10042 state, float brightness, CallbackInfoReturnable<Integer> cir) {
      if (DualWindowService.isCleanPass()) {
         return;
      }
      HitColor hitColor = HitColor.get();
      if (hitColor == null || !hitColor.useFill()) {
         return;
      }
      Float fade = hitColor$fades.get(state);
      if (fade == null || fade <= 0.01F) {
         return;
      }
      int packed = cir.getReturnValue();
      cir.setReturnValue((packed & 0xFFFF) | (10 << 16));
   }

   @Inject(
      method = {"method_4054"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_11659;method_73490(Lnet/minecraft/class_3879;Ljava/lang/Object;Lnet/minecraft/class_4587;Lnet/minecraft/class_1921;IIILnet/minecraft/class_1058;ILnet/minecraft/class_11683$class_11792;)V",
         shift = Shift.AFTER
      )},
      require = 0
   )
   private void hitColor$renderSkinLayers(
      class_10042 state, class_4587 matrices, class_11659 queue, class_12075 cameraRenderState, CallbackInfo ci
   ) {
      if (DualWindowService.isCleanPass()) {
         return;
      }
      HitColor hitColor = HitColor.get();
      if (hitColor == null || !hitColor.isEnabled()) {
         return;
      }
      Float fade = hitColor$fades.get(state);
      if (fade == null || fade <= 0.01F) {
         return;
      }

      class_1921 translucentLayer = this.method_24302(state, true, true, false);
      if (translucentLayer == null) {
         return;
      }

      if (hitColor.useFill()) {
         int fillRgb = hitColor.getFillColorRgb();
         int alpha = Math.max(0, Math.min(255, Math.round(255.0F * hitColor.fillAlpha.getValue().floatValue() * fade)));
         int fillArgb = (alpha << 24) | (fillRgb & 0x00FFFFFF);
         queue.method_73490(this.field_4737, state, matrices, translucentLayer, 0xF000F0, 655360, fillArgb, null, 0, null);
      }
   }
}
