package ru.mentions.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2338;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;

@ModuleInfo(
   name = "AutoBridge",
   desc = "Автоматический Ninja-Bridge (приседание на краю блока)",
   category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class AutoBridge extends Module {
   @Override
   public void onDisable() {
      if (mc.field_1690 != null) {
         mc.field_1690.field_1832.method_23481(false);
      }
      super.onDisable();
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1690 == null) {
         return;
      }

      class_2338 below = mc.field_1724.method_24515().method_10074();
      boolean onEdge = mc.field_1724.method_24828() && mc.field_1687.method_8320(below).method_45474();
      mc.field_1690.field_1832.method_23481(onEdge);
   }
}
