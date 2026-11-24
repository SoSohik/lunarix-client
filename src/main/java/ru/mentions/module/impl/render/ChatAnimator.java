package ru.mentions.module.impl.render;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "Chat Animator",
   desc = "Плавные анимированные переходы и скролл сообщений в чате",
   category = Category.RENDER
)
@Environment(EnvType.CLIENT)
public class ChatAnimator extends Module {
   public SliderSetting animSpeed = new SliderSetting(this, "Скорость", 10.0F, 1.0F, 20.0F, 0.5F);
   private static ChatAnimator INSTANCE;

   public ChatAnimator() {
      INSTANCE = this;
   }

   public static boolean isAnimEnabled() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }

   public static float getSpeed() {
      return INSTANCE != null ? INSTANCE.animSpeed.getValue() : 10.0F;
   }
}
