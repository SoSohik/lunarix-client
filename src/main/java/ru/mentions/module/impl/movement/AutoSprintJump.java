package ru.mentions.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;

@ModuleInfo(
   name = "AutoSprintJump",
   desc = "Идеальный тайминг прыжков при беге для максимальной скорости",
   category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class AutoSprintJump extends Module {
   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1690 == null) {
         return;
      }

      boolean moving = mc.field_1690.field_1894.method_1434()
         || mc.field_1690.field_1881.method_1434()
         || mc.field_1690.field_1913.method_1434()
         || mc.field_1690.field_1849.method_1434();

      if (moving && mc.field_1724.method_24828() && !mc.field_1724.method_5715()) {
         mc.field_1724.method_5728(true);
         mc.field_1724.method_6043();
      }
   }
}
