package ru.mentions.module.impl.misc;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.StringSetting;

@ModuleInfo(
   name = "Proxy",
   desc = "Маршрутизация сетевого трафика клиента через SOCKS4/SOCKS5 прокси",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class ProxyModule extends Module {
   public ModeSetting type = new ModeSetting(this, "Тип", "SOCKS5", "SOCKS4", "SOCKS5");
   public StringSetting host = new StringSetting(this, "Хост", "127.0.0.1:1080");
   public StringSetting username = new StringSetting(this, "Логин", "");
   public StringSetting password = new StringSetting(this, "Пароль", "");

   private static ProxyModule INSTANCE;

   public ProxyModule() {
      INSTANCE = this;
   }

   public static boolean isProxyEnabled() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }
}
