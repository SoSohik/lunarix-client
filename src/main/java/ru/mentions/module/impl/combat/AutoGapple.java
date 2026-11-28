package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "AutoGapple",
   desc = "Автоматически ест золотое яблоко при низком HP",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class AutoGapple extends Module {
   public final SliderSetting health = new SliderSetting(this, "Здоровье", 12.0F, 2.0F, 20.0F, 0.5F);
   public final BooleanSetting enchanted = new BooleanSetting(this, "Использовать чарку", true);
   public final BooleanSetting swapBack = new BooleanSetting(this, "Возвращать слот", true);

   private boolean eating = false;
   private int prevSlot = -1;

   @Override
   public void onDisable() {
      this.stopEating();
      super.onDisable();
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1690 == null) {
         return;
      }

      if (mc.field_1724.method_6032() + mc.field_1724.method_6067() <= this.health.getValue()) {
         int slot = this.findGappleSlot();
         if (slot != -1) {
            if (!this.eating) {
               this.prevSlot = mc.field_1724.method_31548().method_67532();
               this.eating = true;
            }
            mc.field_1724.method_31548().method_61496(slot);
            mc.field_1690.field_1904.method_23481(true);
            return;
         }
      }

      if (this.eating) {
         this.stopEating();
      }
   }

   private void stopEating() {
      if (this.eating) {
         this.eating = false;
         if (mc.field_1690 != null) {
            mc.field_1690.field_1904.method_23481(false);
         }
         if (this.swapBack.getValue() && this.prevSlot != -1 && mc.field_1724 != null) {
            mc.field_1724.method_31548().method_61496(this.prevSlot);
         }
         this.prevSlot = -1;
      }
   }

   private int findGappleSlot() {
      for (int i = 0; i < 9; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (stack.method_7909() == class_1802.field_8463 || (this.enchanted.getValue() && stack.method_7909() == class_1802.field_8367)) {
            return i;
         }
      }
      return -1;
   }
}
