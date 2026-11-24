package ru.mentions.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_11659;
import net.minecraft.class_12122;
import net.minecraft.class_12152;
import net.minecraft.class_1268;
import net.minecraft.class_1306;
import net.minecraft.class_1309;
import net.minecraft.class_1764;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_310;
import net.minecraft.class_4587;
import net.minecraft.class_742;
import net.minecraft.class_746;
import net.minecraft.class_759;
import net.minecraft.class_7833;
import net.minecraft.class_811;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.mentions.manager.event_impl.GlassHandsRenderEvent;
import ru.mentions.manager.event_impl.HandAnimationEvent;
import ru.mentions.manager.event_impl.RenderItemEvent;
import ru.mentions.module.impl.render.GlassHands;
import ru.mentions.module.impl.render.HandAura;
import ru.mentions.module.impl.render.Hands;
import ru.mentions.module.impl.render.NoRender;
import ru.mentions.module.impl.render.SwingAnimation;
import ru.mentions.screen.HandsEditor;
import ru.mentions.window.DualWindowService;

@Environment(EnvType.CLIENT)
@Mixin({class_759.class})
public abstract class HeldItemRendererMixin {
   @Shadow
   protected abstract void method_3219(class_4587 matrices, class_11659 queue, int light, float equipProgress, float swingProgress, class_1306 arm);

   @Shadow
   protected abstract void method_3224(class_4587 matrices, class_1306 arm, float equipProgress);

   @Shadow
   protected abstract void method_65816(float swingProgress, class_4587 matrices, int side, class_1306 arm);

   @Shadow
   public abstract void method_3233(class_1309 entity, class_1799 item, class_811 mode, class_4587 matrices, class_11659 queue, int light);

   @WrapWithCondition(
      method = {"method_3222"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_4587;method_22907(Lorg/joml/Quaternionfc;)V",
         ordinal = 1
      )}
   )
   private boolean cancelMapRotationX(class_4587 matrices, Quaternionfc quaternion) {
      return DualWindowService.isCleanPass();
   }

   @WrapWithCondition(
      method = {"method_3222"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_4587;method_22907(Lorg/joml/Quaternionfc;)V",
         ordinal = 2
      )}
   )
   private boolean cancelMapRotationY(class_4587 matrices, Quaternionfc quaternion) {
      return DualWindowService.isCleanPass();
   }

   @WrapOperation(
      method = {"method_22976"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_4587;method_22907(Lorg/joml/Quaternionfc;)V",
         ordinal = 0
      )},
      slice = {@Slice(
         from = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/class_759;method_33303(Lnet/minecraft/class_746;)Lnet/minecraft/class_759$class_5773;"
         ),
         to = @At(
            value = "FIELD",
            target = "Lnet/minecraft/class_759$class_5773;field_28387:Z"
         )
      )}
   )
   private void replacePitchRotation(class_4587 matrices, Quaternionfc quaternion, Operation<Void> original, @Local(ordinal = 3) float h) {
      if (DualWindowService.isCleanPass()) {
         original.call(new Object[]{matrices, quaternion});
      } else {
         if (!NoRender.getInstance().removeCamreZalupa.getValue()) {
            float cameraPitch = class_310.method_1551().field_1773.method_19418().method_19329();
            matrices.method_22907(class_7833.field_40714.rotationDegrees((cameraPitch - h) * 0.1F));
         }
      }
   }

   @WrapOperation(
      method = {"method_22976"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_4587;method_22907(Lorg/joml/Quaternionfc;)V",
         ordinal = 1
      )},
      slice = {@Slice(
         from = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/class_759;method_33303(Lnet/minecraft/class_746;)Lnet/minecraft/class_759$class_5773;"
         ),
         to = @At(
            value = "FIELD",
            target = "Lnet/minecraft/class_759$class_5773;field_28387:Z"
         )
      )}
   )
   private void replaceYawRotation(class_4587 matrices, Quaternionfc quaternion, Operation<Void> original, @Local(ordinal = 4) float i) {
      if (DualWindowService.isCleanPass()) {
         original.call(new Object[]{matrices, quaternion});
      } else {
         if (!NoRender.getInstance().removeCamreZalupa.getValue()) {
            float cameraYaw = class_310.method_1551().field_1773.method_19418().method_19330();
            matrices.method_22907(class_7833.field_40716.rotationDegrees((cameraYaw - i) * 0.1F));
         }
      }
   }

   @ModifyExpressionValue(
      method = {"method_22976"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/class_759$class_5773;field_28387:Z"
      )}
   )
   private boolean white$showEditorMainHand(boolean original) {
      return original || !DualWindowService.isCleanPass() && HandsEditor.getInstance().isActive();
   }

   @ModifyExpressionValue(
      method = {"method_22976"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/class_759$class_5773;field_28388:Z"
      )}
   )
   private boolean white$showEditorOffHand(boolean original) {
      return original || !DualWindowService.isCleanPass() && HandsEditor.getInstance().isActive();
   }

   @ModifyArg(
      method = {"method_22976"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_759;method_3228(Lnet/minecraft/class_742;FFLnet/minecraft/class_1268;FLnet/minecraft/class_1799;FLnet/minecraft/class_4587;Lnet/minecraft/class_11659;I)V",
         ordinal = 0
      ),
      index = 5
   )
   private class_1799 white$useEditorMainHandItem(class_1799 original) {
      if (!DualWindowService.isCleanPass() && HandsEditor.getInstance().isActive()) {
         class_746 player = class_310.method_1551().field_1724;
         return player == null ? original : HandsEditor.getInstance().previewStackFor(player.method_6068());
      } else {
         return original;
      }
   }

   @ModifyArg(
      method = {"method_22976"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_759;method_3228(Lnet/minecraft/class_742;FFLnet/minecraft/class_1268;FLnet/minecraft/class_1799;FLnet/minecraft/class_4587;Lnet/minecraft/class_11659;I)V",
         ordinal = 1
      ),
      index = 5
   )
   private class_1799 white$useEditorOffHandItem(class_1799 original) {
      if (!DualWindowService.isCleanPass() && HandsEditor.getInstance().isActive()) {
         class_746 player = class_310.method_1551().field_1724;
         return player == null ? original : HandsEditor.getInstance().previewStackFor(player.method_6068().method_5928());
      } else {
         return original;
      }
   }

   @Inject(
      method = {"method_22976"},
      at = {@At("HEAD")}
   )
   private void onRenderItemPre(float tickProgress, class_4587 matrices, class_11659 queue, class_746 player, int light, CallbackInfo ci) {
      if (!DualWindowService.isCleanPass()) {
         HandsEditor editor = HandsEditor.getInstance();
         if (editor.isActive()) {
            editor.captureBeforeHands();
         } else {
            GlassHands glassHands = GlassHands.getInstance();
            if (glassHands != null && glassHands.isEnabled()) {
               new GlassHandsRenderEvent(GlassHandsRenderEvent.Phase.PRE, matrices, tickProgress).hook();
            }
         }
      }
   }

   @Inject(
      method = {"method_22976"},
      at = {@At("TAIL")}
   )
   private void onRenderItemPost(float tickProgress, class_4587 matrices, class_11659 queue, class_746 player, int light, CallbackInfo ci) {
      if (!DualWindowService.isCleanPass()) {
         if (!HandsEditor.getInstance().isActive()) {
            GlassHands glassHands = GlassHands.getInstance();
            if (glassHands != null && glassHands.isEnabled()) {
               new GlassHandsRenderEvent(GlassHandsRenderEvent.Phase.POST, matrices, tickProgress).hook();
            }
         }

         HandAura.renderHandsAura(matrices);
      }
   }

   @Inject(
      method = {"method_3228"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_4587;method_22903()V",
         shift = Shift.AFTER,
         ordinal = 0
      )}
   )
   private void onRenderFirstPersonItem(
      class_742 player,
      float tickProgress,
      float pitch,
      class_1268 hand,
      float swingProgress,
      class_1799 item,
      float equipProgress,
      class_4587 matrices,
      class_11659 orderedRenderCommandQueue,
      int light,
      CallbackInfo ci
   ) {
      if (!DualWindowService.isCleanPass()) {
         class_1306 arm = hand == class_1268.field_5808 ? player.method_6068() : player.method_6068().method_5928();
         RenderItemEvent event = new RenderItemEvent(matrices, hand, arm);
         event.hook();
         Hands hands;
         if (!item.method_7960() && (hands = Hands.get()) != null) {
            hands.applyHandTranslation(matrices, arm);
         }
      }
   }

   @WrapWithCondition(
      method = {"method_3228"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_759;method_3224(Lnet/minecraft/class_4587;Lnet/minecraft/class_1306;F)V",
         ordinal = 4
      )}
   )
   private boolean cancelEquipOffsetForCustomAnim(class_759 instance, class_4587 matrices, class_1306 arm, float equipProgress) {
      if (arm != class_310.method_1551().field_1724.method_6068()) {
         return true;
      } else {
         SwingAnimation hands = SwingAnimation.get();
         return hands != null && hands.isEnabled() && hands.auraCheck() ? hands.swingMode.is("Отключено") : true;
      }
   }

   @WrapOperation(
      method = {"method_3228"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_759;method_65816(FLnet/minecraft/class_4587;ILnet/minecraft/class_1306;)V"
      )}
   )
   private void handAnimationHook(
      class_759 instance,
      float swingProgress,
      class_4587 matrices,
      int armX,
      class_1306 arm,
      Operation<Void> original,
      @Local(ordinal = 0,argsOnly = true) class_742 player,
      @Local(ordinal = 0,argsOnly = true) class_1268 hand,
      @Local(ordinal = 3,argsOnly = true) float equipProgress,
      @Local(ordinal = 0,argsOnly = true) class_1799 item
   ) {
      if (item.method_7909() instanceof class_1764) {
         original.call(new Object[]{instance, swingProgress, matrices, armX, arm});
      } else {
         HandAnimationEvent event = new HandAnimationEvent(matrices, hand, swingProgress, equipProgress, arm);
         event.hook();
         if (!event.isCancelled()) {
            original.call(new Object[]{instance, swingProgress, matrices, armX, arm});
         }
      }
   }

   @Inject(
      method = {"method_3228"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_759;method_3233(Lnet/minecraft/class_1309;Lnet/minecraft/class_1799;Lnet/minecraft/class_811;Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;I)V",
         ordinal = 0
      )}
   )
   public void injectBeforeRenderCrossBowItem(
      class_742 player,
      float tickProgress,
      float pitch,
      class_1268 hand,
      float swingProgress,
      class_1799 item,
      float equipProgress,
      class_4587 matrices,
      class_11659 orderedRenderCommandQueue,
      int light,
      CallbackInfo ci
   ) {
      if (!DualWindowService.isCleanPass()) {
         Hands viewModel = Hands.get();
         if (viewModel.shouldApplyTransforms()) {
            boolean isMainHand = hand == class_1268.field_5808;
            class_1306 arm = isMainHand ? player.method_6068() : player.method_6068().method_5928();
            viewModel.applyHandScale(matrices, arm);
            HandsEditor.getInstance().updateHandBounds(arm, matrices);
         }
      }
   }

   @Inject(
      method = {"method_3228"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_759;method_3233(Lnet/minecraft/class_1309;Lnet/minecraft/class_1799;Lnet/minecraft/class_811;Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;I)V",
         ordinal = 1
      )}
   )
   public void injectBeforeRenderItem(
      class_742 player,
      float tickDelta,
      float pitch,
      class_1268 hand,
      float swingProgress,
      class_1799 item,
      float equipProgress,
      class_4587 matrices,
      class_11659 orderedRenderCommandQueue,
      int light,
      CallbackInfo ci
   ) {
      if (!DualWindowService.isCleanPass()) {
         Hands viewModel = Hands.get();
         if (viewModel.shouldApplyTransforms()) {
            boolean isMainHand = hand == class_1268.field_5808;
            class_1306 arm = isMainHand ? player.method_6068() : player.method_6068().method_5928();
            viewModel.applyHandScale(matrices, arm);
            HandsEditor.getInstance().updateHandBounds(arm, matrices);
         }
      }
   }
}
