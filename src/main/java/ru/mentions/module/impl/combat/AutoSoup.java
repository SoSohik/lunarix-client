package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1268;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.math.TimerUtil;

@ModuleInfo(
   name = "AutoSoup",
   desc = "Мгновенно пьёт суп из хотбара при низком HP (Soup PvP)",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoSoup extends Module {
   public final SliderSetting health = new SliderSetting(this, "Здоровье", 13.0F, 2.0F, 20.0F, 0.5F);
   public final SliderSetting delay = new SliderSetting(this, "Задержка (мс)", 100.0F, 0.0F, 500.0F, 25.0F);
   public final BooleanSetting dropBowl = new BooleanSetting(this, "Выбрасывать миску", true);

   private final TimerUtil timer = new TimerUtil();

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1761 == null) {
         return;
      }

      if (mc.field_1724.method_6032() <= this.health.getValue() && this.timer.finished(this.delay.getValue().longValue())) {
         int slot = findSoupSlot();
         if (slot != -1) {
            int old = mc.field_1724.method_31548().field_7545;
            mc.field_1724.method_31548().field_7545 = slot;
            mc.field_1761.method_2919(mc.field_1724, class_1268.field_5808);
            if (this.dropBowl.getValue()) {
               mc.field_1724.method_7290(false);
            }
            mc.field_1724.method_31548().field_7545 = old;
            this.timer.reset();
         }
      }
   }

   private static int findSoupSlot() {
      for (int i = 0; i < 9; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (stack.method_7909() == class_1802.field_8680) {
            return i;
         }
      }
      return -1;
   }
}
