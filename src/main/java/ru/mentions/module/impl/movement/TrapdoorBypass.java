package ru.mentions.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2338;
import net.minecraft.class_2680;
import net.minecraft.class_2533;
import ru.mentions.manager.event_impl.EventMoveInput;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "Trapdoor Bypass",
   desc = "Позволяет быстро проходить и проползать сквозь люки на серверах",
   category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class TrapdoorBypass extends Module {
   public BooleanSetting autoCrouch = new BooleanSetting(this, "Авто-приседание", true);

   @EventHandler
   public void onMove(EventMoveInput event) {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      class_2338 pos = mc.field_1724.method_24515();
      class_2680 state = mc.field_1687.method_8320(pos);

      if (state.method_26204() instanceof class_2533) {
         if (autoCrouch.getValue()) {
            net.minecraft.class_10185 in = event.getInput();
            event.setInput(new net.minecraft.class_10185(in.comp_3160(), in.comp_3161(), in.comp_3162(), in.comp_3163(), in.comp_3164(), true, in.comp_3165()));
         }
      }
   }
}
