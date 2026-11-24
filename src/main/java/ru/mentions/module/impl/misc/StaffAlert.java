package ru.mentions.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_634;
import net.minecraft.class_640;
import ru.mentions.manager.event_impl.EventTick;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.utils.math.ChatUtils;

import java.util.*;

@ModuleInfo(
   name = "Staff Alert",
   desc = "Оповещает о появлении модераторов и администрации в табе или ванише",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class StaffAlert extends Module {
   public BooleanSetting soundNotify = new BooleanSetting(this, "Звуковое оповещение", true);
   public BooleanSetting autoLeave = new BooleanSetting(this, "Авто-выход при админе", false);

   private final Set<String> knownStaff = new HashSet<>();
   private final Set<String> staffKeywords = Set.of("admin", "moder", "helper", "curator", "owner", "dev", "админ", "модер", "хелпер");
   private boolean leaveSent = false;

   @EventHandler
   public void onTick(EventTick event) {
      if (mc.field_1724 == null) return;
      class_634 handler = mc.method_1562();
      if (handler == null) return;

      Collection<class_640> playerList = handler.method_2880();
      if (playerList == null || playerList.isEmpty()) return;

      for (class_640 entry : new ArrayList<>(playerList)) {
         if (entry == null || entry.method_2966() == null) continue;
         String rawName = entry.method_2966().getName();
         if (rawName == null || rawName.isEmpty()) continue;
         String name = rawName.toLowerCase(Locale.ROOT);
         for (String kw : staffKeywords) {
            if (name.contains(kw) && knownStaff.add(name)) {
               ChatUtils.addChatMessage("§c[StaffAlert] §fОбнаружен персонал: §e" + rawName);
               this.tryAutoLeave();
               break;
            }
         }
      }
   }

   private void tryAutoLeave() {
      if (!this.autoLeave.getValue() || this.leaveSent) return;
      if (mc.field_1724 == null || mc.field_1724.field_3944 == null) return;
      this.leaveSent = true;
      mc.field_1724.field_3944.method_45730("hub");
   }

   @Override
   protected void onDisable() {
      super.onDisable();
      this.leaveSent = false;
   }
}
