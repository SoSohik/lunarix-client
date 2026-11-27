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
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.math.TimerUtil;

@ModuleInfo(
   name = "AutoPearlCatch",
   desc = "Автоматически кидает перл вниз, если вас высоко подкинули",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoPearlCatch extends Module {
   public final SliderSetting fallThreshold = new SliderSetting(this, "Высота падения", 8.0F, 4.0F, 25.0F, 1.0F);
   private final TimerUtil cooldown = new TimerUtil();

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1761 == null) {
         return;
      }

      if (!mc.field_1724.method_24828()
         && mc.field_1724.field_6017 >= this.fallThreshold.getValue()
         && this.cooldown.finished(1500L)) {
         int pearlSlot = findPearlSlot();
         if (pearlSlot != -1) {
            int oldSlot = mc.field_1724.method_31548().field_7545;
            float oldPitch = mc.field_1724.method_36455();
            mc.field_1724.method_36457(89.0F);
            mc.field_1724.method_31548().field_7545 = pearlSlot;
            mc.field_1761.method_2919(mc.field_1724, class_1268.field_5808);
            mc.field_1724.method_31548().field_7545 = oldSlot;
            mc.field_1724.method_36457(oldPitch);
            this.cooldown.reset();
         }
      }
   }

   private static int findPearlSlot() {
      for (int i = 0; i < 9; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (stack.method_7909() == class_1802.field_8634) {
            return i;
         }
      }
      return -1;
   }
}
