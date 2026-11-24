package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_2596;
import net.minecraft.class_2663;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.utils.math.ChatUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@ModuleInfo(
   name = "Totem Pop Notifier",
   desc = "Считает и оповещает в чат о сбитых тотемах у противников",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class TotemPopNotifier extends Module {
   public BooleanSetting notifyChat = new BooleanSetting(this, "Писать в чат", true);

   private final Map<UUID, Integer> popCount = new HashMap<>();

   @EventHandler
   public void onPacket(EventPacket event) {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      class_2596<?> p = event.getPacket();

      if (p instanceof class_2663 statusPacket) {
         if (statusPacket.method_11470() == 35) {
            class_1297 entity = statusPacket.method_11469(mc.field_1687);
            if (entity instanceof class_1657 player && player != mc.field_1724) {
               UUID id = player.method_5667();
               int count = popCount.getOrDefault(id, 0) + 1;
               popCount.put(id, count);

               if (notifyChat.getValue()) {
                  ChatUtils.addChatMessage("§d[TotemPop] §fИгрок §e" + player.method_5477().getString() + " §fпотерял тотем! §7(Всего: §c" + count + "§7)");
               }
            }
         }
      }
   }

   public int getPops(UUID uuid) {
      return popCount.getOrDefault(uuid, 0);
   }

   @Override
   public void onDisable() {
      super.onDisable();
      popCount.clear();
   }
}
