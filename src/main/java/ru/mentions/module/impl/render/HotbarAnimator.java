package ru.mentions.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_310;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Hotbar Animator",
   desc = "Плавная анимация переключения слотов в хотбаре",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class HotbarAnimator extends Module {
   public SliderSetting speed = new SliderSetting(this, "Скорость", 12.0F, 1.0F, 30.0F, 1.0F);

   private static HotbarAnimator INSTANCE;
   private float visualSlot = -1.0F;
   private long lastNanos = 0L;

   public HotbarAnimator() {
      INSTANCE = this;
   }

   public static boolean isHotbarAnim() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static void tickVisualSlot() {
      HotbarAnimator inst = INSTANCE;
      if (inst == null) {
         return;
      }

      class_310 mc = class_310.method_1551();
      if (mc.field_1724 == null || mc.field_1724.method_31548() == null) {
         inst.visualSlot = -1.0F;
         return;
      }

      int target = mc.field_1724.method_31548().method_67532();
      if (inst.visualSlot < 0.0F) {
         inst.visualSlot = (float)target;
      }

      long now = System.nanoTime();
      float dt = inst.lastNanos == 0L ? 0.016F : Math.min(0.1F, (float)(now - inst.lastNanos) / 1.0E9F);
      inst.lastNanos = now;
      float diff = (float)target - inst.visualSlot;
      inst.visualSlot += diff * Math.min(1.0F, inst.speed.getValue().floatValue() * dt);
      if (Math.abs(diff) < 0.002F) {
         inst.visualSlot = (float)target;
      }
   }

   public static float getSelectionOffsetX() {
      HotbarAnimator inst = INSTANCE;
      if (inst == null || !inst.isEnabled() || inst.visualSlot < 0.0F) {
         return 0.0F;
      }

      class_310 mc = class_310.method_1551();
      if (mc.field_1724 == null || mc.field_1724.method_31548() == null) {
         return 0.0F;
      }

      int target = mc.field_1724.method_31548().method_67532();
      return (inst.visualSlot - (float)target) * 20.0F;
   }

   @Override
   protected void onDisable() {
      this.visualSlot = -1.0F;
      this.lastNanos = 0L;
   }
}
