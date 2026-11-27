package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2828.class_2829;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.ModeSetting;

@ModuleInfo(
   name = "CriticalsPlus",
   desc = "Улучшенные криты (Packet / MiniJump / LowHop)",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class CriticalsPlus extends Module {
   public final ModeSetting mode = new ModeSetting(this, "Режим", "Packet", "Packet", "MiniJump", "LowHop");

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.method_1562() == null) {
         return;
      }

      if (AttackAura.target != null && mc.field_1724.method_24828() && mc.field_1724.method_7261(0.5F) >= 0.9F) {
         if (this.mode.is("Packet")) {
            double x = mc.field_1724.method_23317();
            double y = mc.field_1724.method_23318();
            double z = mc.field_1724.method_23321();
            mc.method_1562().method_52787(new class_2829(x, y + 0.0625, z, false, mc.field_1724.field_5976));
            mc.method_1562().method_52787(new class_2829(x, y, z, false, mc.field_1724.field_5976));
         } else if (this.mode.is("MiniJump")) {
            mc.field_1724.method_18800(mc.field_1724.method_18798().field_1352, 0.1, mc.field_1724.method_18798().field_1350);
         } else if (this.mode.is("LowHop")) {
            mc.field_1724.method_18800(mc.field_1724.method_18798().field_1352, 0.25, mc.field_1724.method_18798().field_1350);
         }
      }
   }
}
