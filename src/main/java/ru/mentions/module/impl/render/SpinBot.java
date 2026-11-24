package ru.mentions.module.impl.render;

import java.util.Random;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Spin Bot",
   desc = "Крутит модель игрока только визуально (F5/3-е лицо), сервер не видит",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class SpinBot extends Module {
   public final SliderSetting speed = new SliderSetting(this, "Скорость", 8.0F, 1.0F, 20.0F, 0.5F);
   public final ModeSetting mode = new ModeSetting(this, "Режим", "Spin", "Wobble", "Random");
   private final Random random = new Random();
   private float spinOffset = 0.0F;
   private float wobbleOffset = 0.0F;
   private boolean wobbleDir = true;
   private float randomOffset = 0.0F;
   private static SpinBot INSTANCE;

   public SpinBot() {
      INSTANCE = this;
   }

   public static float getVisualYawOffset() {
      return INSTANCE != null && INSTANCE.isEnabled() ? INSTANCE.spinOffset : 0.0F;
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1755 != null) {
         return;
      }

      float delta = this.speed.getValue();
      if (this.mode.is("Spin")) {
         this.spinOffset = this.spinOffset + delta;
         if (this.spinOffset > 360.0F) {
            this.spinOffset -= 360.0F;
         } else if (this.spinOffset < -360.0F) {
            this.spinOffset += 360.0F;
         }
      } else if (this.mode.is("Wobble")) {
         this.wobbleOffset = this.wobbleOffset + (this.wobbleDir ? delta * 0.3F : -delta * 0.3F);
         if (this.wobbleOffset > 45.0F) {
            this.wobbleOffset = 45.0F;
            this.wobbleDir = false;
         } else if (this.wobbleOffset < -45.0F) {
            this.wobbleOffset = -45.0F;
            this.wobbleDir = true;
         }

         this.spinOffset = this.wobbleOffset;
      } else {
         float jitter = (this.random.nextFloat() - 0.5F) * 2.0F * delta;
         this.randomOffset = this.randomOffset * 0.6F + jitter * 0.4F;
         this.spinOffset = this.randomOffset;
      }
   }

   @Override
   protected void onDisable() {
      this.spinOffset = 0.0F;
      this.wobbleOffset = 0.0F;
      this.randomOffset = 0.0F;
   }
}
