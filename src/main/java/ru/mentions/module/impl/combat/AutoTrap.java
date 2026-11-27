package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1268;
import net.minecraft.class_1309;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_243;
import net.minecraft.class_3965;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.math.TimerUtil;

@ModuleInfo(
   name = "AutoTrap",
   desc = "Автоматически застраивает цель обсидианом",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoTrap extends Module {
   public final SliderSetting range = new SliderSetting(this, "Дистанция", 4.5F, 2.5F, 6.0F, 0.5F);
   public final SliderSetting delay = new SliderSetting(this, "Задержка (мс)", 60.0F, 0.0F, 250.0F, 10.0F);

   private final TimerUtil timer = new TimerUtil();
   private static final int[][] OFFSETS = {
      {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1},
      {1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1},
      {0, 2, 0}
   };

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null) {
         return;
      }

      class_1309 target = AttackAura.target;
      if (target == null || !target.method_5805() || mc.field_1724.method_5739(target) > this.range.getValue()) {
         return;
      }

      if (!this.timer.finished(this.delay.getValue().longValue())) {
         return;
      }

      int obbySlot = findObsidianSlot();
      if (obbySlot == -1) {
         return;
      }

      class_2338 base = target.method_24515();
      for (int[] off : OFFSETS) {
         class_2338 pos = base.method_10069(off[0], off[1], off[2]);
         if (mc.field_1687.method_8320(pos).method_45474()) {
            int old = mc.field_1724.method_31548().field_7545;
            mc.field_1724.method_31548().field_7545 = obbySlot;
            class_243 hit = new class_243(pos.method_10263() + 0.5, pos.method_10264() + 0.5, pos.method_10260() + 0.5);
            mc.field_1761.method_2896(mc.field_1724, class_1268.field_5808, new class_3965(hit, class_2350.field_11036, pos, false));
            mc.field_1724.method_31548().field_7545 = old;
            this.timer.reset();
            return;
         }
      }
   }

   private static int findObsidianSlot() {
      for (int i = 0; i < 9; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (stack.method_7909() == class_1802.field_8281) {
            return i;
         }
      }
      return -1;
   }
}
