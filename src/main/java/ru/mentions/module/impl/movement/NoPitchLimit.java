package ru.mentions.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;

@ModuleInfo(
   name = "No Pitch Limit",
   desc = "Снимает ванильное ограничение угла наклона камеры (-90 до 90)",
   category = Category.MOVEMENT
)
@Environment(EnvType.CLIENT)
public class NoPitchLimit extends Module {
   private static NoPitchLimit INSTANCE;

   public NoPitchLimit() {
      INSTANCE = this;
   }

   public static boolean isPitchUnlocked() {
      return INSTANCE != null && INSTANCE.isEnabled();
   }
}
