package ru.mentions.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_418;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.utils.math.ChatUtils;

@ModuleInfo(
   name = "Death Coords",
   desc = "Выводит в чат координаты вашей смерти",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class DeathCoords extends Module {
   private boolean sent;

   @Override
   public void onDisable() {
      this.sent = false;
      super.onDisable();
   }

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.field_1724 == null) {
         this.sent = false;
         return;
      }

      if (mc.field_1724.method_6032() > 0.0F) {
         this.sent = false;
         return;
      }

      if (!this.sent && mc.field_1755 instanceof class_418 && mc.field_1724.field_6213 >= 1) {
         int x = (int)mc.field_1724.method_23317();
         int y = (int)mc.field_1724.method_23318();
         int z = (int)mc.field_1724.method_23321();
         ChatUtils.addChatMessage("§7Координаты смерти: §fX: §a" + x + " §fY: §a" + y + " §fZ: §a" + z);
         this.sent = true;
      }
   }
}
