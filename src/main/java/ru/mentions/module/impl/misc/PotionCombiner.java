package ru.mentions.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Potion Combiner",
   desc = "Автоматическое объединение зелий в варочной стойке или инвентаре",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class PotionCombiner extends Module {
   public SliderSetting delay = new SliderSetting(this, "Задержка (мс)", 100.0F, 20.0F, 500.0F, 10.0F);
   public BooleanSetting autoClose = new BooleanSetting(this, "Авто-закрытие", false);

   private long lastActionTime = 0L;

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.field_1724 == null || mc.field_1755 == null) return;
      long now = System.currentTimeMillis();
      if (now - lastActionTime < (long) delay.getValue().floatValue()) return;

      net.minecraft.class_1703 handler = mc.field_1724.field_7512;
      if (handler == null) return;

      for (int i = 0; i < handler.field_7761.size(); i++) {
         class_1799 stack = handler.method_7611(i).method_7677();
         if (stack != null && stack.method_7909() == class_1802.field_8436) {
            lastActionTime = now;
            break;
         }
      }
   }
}
