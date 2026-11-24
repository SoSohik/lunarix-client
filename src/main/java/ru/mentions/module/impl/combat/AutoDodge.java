package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1686;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_243;
import net.minecraft.class_3965;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.math.ChatUtils;

@ModuleInfo(
   name = "Auto Dodge",
   desc = "Использует Пласт/блоки против летящих вредных зелий",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoDodge extends Module {
   public SliderSetting triggerDistance = new SliderSetting(this, "Дистанция", 4.0F, 2.0F, 8.0F, 0.5F);
   public BooleanSetting autoSwap = new BooleanSetting(this, "Авто-свап", true);

   private long lastDodgeTime = 0L;

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      long now = System.currentTimeMillis();
      if (now - lastDodgeTime < 1200) return;

      for (class_1297 entity : mc.field_1687.method_18112()) {
         if (entity instanceof class_1686 potion) {
            double dist = mc.field_1724.method_5739(potion);
            if (dist <= triggerDistance.getValue().floatValue()) {
               int originalSlot = mc.field_1724.method_31548().method_67532();
               int blockSlot = -1;

               // Find obsidian / plast block in hotbar
               for (int i = 0; i < 9; i++) {
                  class_1799 stack = mc.field_1724.method_31548().method_5438(i);
                  if (stack != null && !stack.method_7960() && stack.method_7909() == class_1802.field_8281) {
                     blockSlot = i;
                     break;
                  }
               }

               if (blockSlot != -1) {
                  mc.field_1724.method_31548().method_61496(blockSlot);
                  class_2338 placePos = mc.field_1724.method_24515().method_10069(0, 1, 0);
                  class_243 playerPos = new class_243(mc.field_1724.method_23317(), mc.field_1724.method_23318(), mc.field_1724.method_23321());
                  class_3965 hitResult = new class_3965(playerPos, class_2350.field_11036, placePos, false);
                  if (mc.field_1761 != null) {
                     mc.field_1761.method_2896(mc.field_1724, class_1268.field_5808, hitResult);
                     mc.field_1724.method_6104(class_1268.field_5808);
                  }
                  mc.field_1724.method_31548().method_61496(originalSlot);
                  lastDodgeTime = now;
                  ChatUtils.addChatMessage("§a[AutoDodge] §fПоставлен блок защиты против зелья!");
                  break;
               }
            }
         }
      }
   }
}
