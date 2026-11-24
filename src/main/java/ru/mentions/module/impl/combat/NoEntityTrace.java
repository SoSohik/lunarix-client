package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "No Entity Trace",
   desc = "Позволяет копать и взаимодействовать с блоками сквозь существ",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class NoEntityTrace extends Module {
   public BooleanSetting onlyPickaxe = new BooleanSetting(this, "Только с киркой", true);

   private static NoEntityTrace INSTANCE;

   public NoEntityTrace() {
      INSTANCE = this;
   }

   public static boolean shouldIgnoreEntities() {
      if (INSTANCE != null && INSTANCE.isEnabled()) {
         if (INSTANCE.onlyPickaxe.getValue()) {
            if (INSTANCE.mc.field_1724 != null) {
               net.minecraft.class_1799 stack = INSTANCE.mc.field_1724.method_6047();
               return stack.method_7909() instanceof net.minecraft.class_1811; // MiningToolItem / Pickaxe
            }
         }
         return true;
      }
      return false;
   }
}
