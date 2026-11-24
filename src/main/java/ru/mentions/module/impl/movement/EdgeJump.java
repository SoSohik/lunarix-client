package ru.mentions.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_238;
import ru.mentions.manager.event_impl.EventMoveInput;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "Edge Jump",
   desc = "Автоматический прыжок с самого края блока для максимальной дальности",
   category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class EdgeJump extends Module {
   public BooleanSetting onlySneak = new BooleanSetting(this, "Только крадучись", false);

   @EventHandler
   public void onMoveInput(EventMoveInput event) {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      if (!mc.field_1724.method_24828()) return;
      if (onlySneak.getValue() && !mc.field_1724.method_5715()) return;

      class_238 box = mc.field_1724.method_5829().method_1009(0.0, -0.5, 0.0);
      boolean hasBlocksBelow = mc.field_1687.method_20812(mc.field_1724, box).iterator().hasNext();

      if (!hasBlocksBelow) {
         mc.field_1724.method_6043();
      }
   }
}
