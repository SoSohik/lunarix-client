package ru.mentions.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2246;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "NoCobweb",
   desc = "Убирает замедление в паутине",
   category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class NoCobweb extends Module {
   public final SliderSetting speed = new SliderSetting(this, "Скорость", 0.22F, 0.1F, 0.5F, 0.02F);

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1687 == null) {
         return;
      }

      if (mc.field_1687.method_8320(mc.field_1724.method_24515()).method_26204() == class_2246.field_10343) {
         double yaw = Math.toRadians(mc.field_1724.method_36454());
         float forward = (mc.field_1690.field_1894.method_1434() ? 1.0F : 0.0F) - (mc.field_1690.field_1881.method_1434() ? 1.0F : 0.0F);
         if (forward != 0.0F) {
            double spd = this.speed.getValue() * Math.signum(forward);
            mc.field_1724.method_18800(-Math.sin(yaw) * spd, mc.field_1724.method_18798().field_1351, Math.cos(yaw) * spd);
         }
      }
   }
}
