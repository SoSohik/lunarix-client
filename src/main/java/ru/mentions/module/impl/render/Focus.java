package ru.mentions.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1542;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_3965;
import net.minecraft.class_3966;
import net.minecraft.class_4184;
import net.minecraft.class_239.class_240;
import ru.mentions.manager.event_impl.EventDisplay;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.render.FocusBlurPipeline;

@ModuleInfo(
   name = "Focus",
   desc = "Автофокус і розмиття фону при затримці погляду на цілі",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class Focus extends Module {
   public final SliderSetting delay = new SliderSetting(this, "Затримка", 1.1F, 0.2F, 2.5F, 0.1F);
   public final SliderSetting strength = new SliderSetting(this, "Сила розмиття", 0.9F, 0.2F, 1.0F, 0.05F);

   private float focusRadius = 0.18F;
   private float focusDistance = 4.0F;
   private float smoothBlend = 0.0F;
   private boolean focusReady = false;
   private long targetSince = 0L;
   private long targetKey = Long.MIN_VALUE;
   private int targetKind = 0;

   private void clearTarget() {
      this.targetKind = 0;
      this.targetKey = Long.MIN_VALUE;
      this.targetSince = 0L;
      this.focusReady = false;
   }

   private static float clamp(float value, float min, float max) {
      return Math.max(min, Math.min(max, value));
   }

   private float entityRadius(class_1297 entity, class_243 hitPos) {
      if (entity instanceof class_1542) {
         return 0.085F;
      }

      class_4184 camera = mc.field_1773 != null ? mc.field_1773.method_19418() : null;
      class_243 eyePos = camera != null && camera.method_71156() != null
         ? camera.method_71156()
         : (mc.field_1724 != null ? mc.field_1724.method_33571() : hitPos);
      float dist = Math.max(1.0F, (float)eyePos.method_1022(hitPos));
      float size = Math.max(entity.method_17681(), entity.method_17682());
      return clamp(0.075F + size / dist * 0.32F, 0.1F, 0.24F);
   }

   @Override
   protected void onEnable() {
      this.clearTarget();
      this.smoothBlend = 0.0F;
   }

   @Override
   protected void onDisable() {
      this.clearTarget();
      this.smoothBlend = 0.0F;
      FocusBlurPipeline.close();
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.field_1724 != null && mc.field_1687 != null && mc.field_1755 == null) {
         class_239 hit = mc.field_1765;
         if (hit != null && hit.method_17783() != class_240.field_1333) {
            int kind;
            long key;
            float radius;
            if (hit instanceof class_3966 entityHit) {
               class_1297 entity = entityHit.method_17782();
               kind = 2;
               key = entity.method_5628();
               radius = this.entityRadius(entity, hit.method_17784());
            } else {
               if (!(hit instanceof class_3965 blockHit)) {
                  this.clearTarget();
                  return;
               }
               kind = 1;
               key = blockHit.method_17777().method_10063();
               radius = 0.19F;
            }

            long now = System.nanoTime();
            if (kind != this.targetKind || key != this.targetKey) {
               this.targetKind = kind;
               this.targetKey = key;
               this.targetSince = now;
               this.focusReady = false;
            }

            class_4184 camera = mc.field_1773 != null ? mc.field_1773.method_19418() : null;
            class_243 eyePos = camera != null && camera.method_71156() != null ? camera.method_71156() : mc.field_1724.method_33571();
            this.focusDistance = Math.max(0.1F, (float)eyePos.method_1022(hit.method_17784()));
            this.focusRadius = radius;
            long delayNs = (long)(this.delay.getValue() * 1.0E9F);
            this.focusReady = (now - this.targetSince) >= delayNs;
         } else {
            this.clearTarget();
         }
      } else {
         this.clearTarget();
      }
   }

   @EventHandler
   public void onDisplay(EventDisplay event) {
      float target = this.focusReady && mc.field_1755 == null ? 1.0F : 0.0F;
      this.smoothBlend += (target - this.smoothBlend) * 0.12F;
      if (this.smoothBlend > 0.005F) {
         FocusBlurPipeline.draw(this.focusRadius, this.smoothBlend, this.strength.getValue());
      }
   }
}
