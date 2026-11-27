package ru.mentions.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.utils.math.TimerUtil;

@ModuleInfo(
   name = "DiscordRPC",
   desc = "Отображает статус игры, сервер и здоровье в Discord Rich Presence",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class DiscordRPC extends Module {
   public final BooleanSetting showServer = new BooleanSetting(this, "Показывать сервер", true);
   public final BooleanSetting showHealth = new BooleanSetting(this, "Показывать здоровье", true);

   private final TimerUtil updateTimer = new TimerUtil();
   private long startTime = 0L;
   private String lastDetails = "";

   @Override
   public void onEnable() {
      this.startTime = System.currentTimeMillis();
      super.onEnable();
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (!this.updateTimer.finished(5000L)) {
         return;
      }
      this.updateTimer.reset();

      String server = "В меню";
      if (mc.field_1724 != null) {
         if (this.showServer.getValue() && mc.method_1558() != null) {
            server = "Сервер: " + mc.method_1558().field_3761;
         } else {
            server = "В игре";
         }
         if (this.showHealth.getValue()) {
            server += String.format(" | HP: %.0f", mc.field_1724.method_6032());
         }
      }
      this.lastDetails = server;
   }

   public String getLastDetails() {
      return this.lastDetails;
   }

   public long getStartTime() {
      return this.startTime;
   }
}
