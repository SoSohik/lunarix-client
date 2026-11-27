package ru.mentions.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2246;
import net.minecraft.class_2248;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "IceSpeed",
   desc = "Ускоряет движение по льду без скольжения",
   category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class IceSpeed extends Module {
   public final SliderSetting multiplier = new SliderSetting(this, "Множитель", 1.35F, 1.05F, 2.5F, 0.05F);

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1687 == null || !mc.field_1724.method_24828()) {
         return;
      }

      class_2248 under = mc.field_1687.method_8320(mc.field_1724.method_24515().method_10074()).method_26204();
      if (under == class_2246.field_10324 || under == class_2246.field_10590 || under == class_2246.field_10099) {
         double mult = this.multiplier.getValue();
         mc.field_1724.method_18800(
            mc.field_1724.method_18798().field_1352 * mult,
            mc.field_1724.method_18798().field_1351,
            mc.field_1724.method_18798().field_1350 * mult
         );
      }
   }
}
