package ru.mentions.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2596;
import net.minecraft.class_2720;
import net.minecraft.class_2856;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "RP Spoofer",
   desc = "Говорит серверу что ресурс-пак загружен, но не применяет его",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class RPSpoofer extends Module {
   public BooleanSetting autoAccept = new BooleanSetting(this, "Авто-принятие", true);

   private static RPSpoofer INSTANCE;

   public RPSpoofer() {
      INSTANCE = this;
   }

   public static boolean isSpoofing() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   @EventHandler
   public void onPacket(EventPacket event) {
      if (!this.isEnabled() || event == null || event.isSend()) {
         return;
      }

      class_2596<?> packet = event.getPacket();
      if (packet instanceof class_2720 sendPacket) {
         if (mc.method_1562() == null) {
            return;
         }
         event.cancel();
         java.util.UUID packId = sendPacket.comp_2158();
         mc.method_1562().method_52787(new class_2856(packId, class_2856.class_2857.field_13018)); // ACCEPTED
         mc.method_1562().method_52787(new class_2856(packId, class_2856.class_2857.field_47704)); // DOWNLOADED
         mc.method_1562().method_52787(new class_2856(packId, class_2856.class_2857.field_13017)); // SUCCESSFULLY_LOADED
      }
   }
}
