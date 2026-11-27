package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1309;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "TargetStrafe",
   desc = "Автоматическое кружение вокруг цели во время боя",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class TargetStrafe extends Module {
   public final SliderSetting radius = new SliderSetting(this, "Радиус", 2.5F, 1.0F, 5.0F, 0.25F);
   public final SliderSetting speed = new SliderSetting(this, "Скорость", 0.26F, 0.1F, 0.6F, 0.02F);
   public final BooleanSetting autoJump = new BooleanSetting(this, "Авто-прыжок", true);

   private int direction = 1;

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1687 == null) {
         return;
      }

      class_1309 target = AttackAura.target;
      if (target == null || !target.method_5805()) {
         return;
      }

      if (mc.field_1724.field_5976) {
         this.direction = -this.direction;
      }

      if (this.autoJump.getValue() && mc.field_1724.method_24828()) {
         mc.field_1724.method_6043();
      }

      double dx = mc.field_1724.method_23317() - target.method_23317();
      double dz = mc.field_1724.method_23321() - target.method_23321();
      double angle = Math.atan2(dz, dx) + this.direction * 0.35;
      double targetX = target.method_23317() + Math.cos(angle) * this.radius.getValue();
      double targetZ = target.method_23321() + Math.sin(angle) * this.radius.getValue();
      double moveYaw = Math.atan2(targetZ - mc.field_1724.method_23321(), targetX - mc.field_1724.method_23317());
      double spd = this.speed.getValue();
      mc.field_1724.method_18800(Math.cos(moveYaw) * spd, mc.field_1724.method_18798().field_1351, Math.sin(moveYaw) * spd);
   }
}
