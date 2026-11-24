package ru.mentions.module.impl.player;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2596;
import net.minecraft.class_7439;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.StringSetting;

@ModuleInfo(
   name = "Auto Auth",
   desc = "Автоматическая авторизация и регистрация на серверах",
   category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class AutoAuth extends Module {
   public StringSetting password = new StringSetting(this, "Пароль", "LunarixPass123");
   public BooleanSetting autoRegister = new BooleanSetting(this, "Авто-регистрация", true);

   private long lastAuthTime = 0L;

   @EventHandler
   public void onPacket(EventPacket event) {
      if (mc.field_1724 == null || mc.field_1687 == null) return;
      class_2596<?> packet = event.getPacket();

      if (packet instanceof class_7439 chatPacket) {
         String message = chatPacket.comp_763().getString().toLowerCase();
         long now = System.currentTimeMillis();
         if (now - lastAuthTime < 2500) return;

         String pass = password.getValue();
         if (message.contains("/login") || message.contains("авториз") || message.contains("войдите")) {
            mc.field_1724.field_3944.method_45730("login " + pass);
            lastAuthTime = now;
         } else if (autoRegister.getValue() && (message.contains("/reg") || message.contains("зарегистр") || message.contains("пароль придум"))) {
            mc.field_1724.field_3944.method_45730("register " + pass + " " + pass);
            lastAuthTime = now;
         }
      }
   }
}
