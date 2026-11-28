package ru.mentions.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Strafe",
   desc = "Контроль траектории в воздухе без потери скорости",
   category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class Strafe extends Module {
   public final SliderSetting speed = new SliderSetting(this, "Скорость", 0.28F, 0.15F, 0.6F, 0.01F);
   public final BooleanSetting airOnly = new BooleanSetting(this, "Только в воздухе", true);

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1690 == null) {
         return;
      }

      if (this.airOnly.getValue() && mc.field_1724.method_24828()) {
         return;
      }

      float forward = (mc.field_1690.field_1894.method_1434() ? 1.0F : 0.0F) - (mc.field_1690.field_1881.method_1434() ? 1.0F : 0.0F);
      float strafe = (mc.field_1690.field_1913.method_1434() ? 1.0F : 0.0F) - (mc.field_1690.field_1849.method_1434() ? 1.0F : 0.0F);
      if (forward == 0.0F && strafe == 0.0F) {
         return;
      }

      double yaw = Math.toRadians(mc.field_1724.method_36454());
      if (forward != 0.0F) {
         if (strafe > 0.0F) {
            yaw += forward > 0.0F ? -Math.PI / 4.0 : Math.PI / 4.0;
         } else if (strafe < 0.0F) {
            yaw += forward > 0.0F ? Math.PI / 4.0 : -Math.PI / 4.0;
         }
         strafe = 0.0F;
         if (forward < 0.0F) {
            yaw += Math.PI;
         }
      } else if (strafe > 0.0F) {
         yaw -= Math.PI / 2.0;
      } else if (strafe < 0.0F) {
         yaw += Math.PI / 2.0;
      }

      double spd = this.speed.getValue();
      mc.field_1724.method_18800(-Math.sin(yaw) * spd, mc.field_1724.method_18798().field_1351, Math.cos(yaw) * spd);
   }
}
