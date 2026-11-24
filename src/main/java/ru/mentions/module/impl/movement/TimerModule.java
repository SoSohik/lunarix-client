package ru.mentions.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Timer",
   desc = "Ускоряет или замедляет игровой таймер клиента",
   category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class TimerModule extends Module {
   public SliderSetting speed = new SliderSetting(this, "Скорость", 1.2F, 0.1F, 10.0F, 0.05F);
   private static float currentMultiplier = 1.0F;
   private static boolean active = false;

   public static float getMultiplier() {
      return active ? currentMultiplier : 1.0F;
   }

   @Override
   public void onEnable() {
      super.onEnable();
      active = true;
      currentMultiplier = speed.getValue();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      active = false;
      currentMultiplier = 1.0F;
   }

   @EventHandler
   public void onTick(EventTick event) {
      if (active) {
         currentMultiplier = speed.getValue();
      }
   }
}
