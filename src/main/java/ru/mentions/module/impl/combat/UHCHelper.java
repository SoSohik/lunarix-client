package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1268;
import net.minecraft.class_1792;
import net.minecraft.class_1799;
import net.minecraft.class_1802;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BindSetting;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;

@ModuleInfo(
   name = "UHC Helper",
   desc = "Утилиты для UHC и KitPvP: авто-лава, вода (MLG), паутина, головы и зажигалка",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class UHCHelper extends Module {
   public final BindSetting lavaKey = new BindSetting(this, "Бинд лавы", -1);
   public final BooleanSetting autoPickupLava = new BooleanSetting(this, "Авто-забор лавы", true);
   public final SliderSetting lavaPickupDelay = new SliderSetting(this, "Задержка забора (мс)", 250.0F, 50.0F, 1000.0F, 50.0F)
      .setVisible(() -> this.autoPickupLava.getValue());
   public final BooleanSetting mlgWater = new BooleanSetting(this, "MLG Вода при падении", true);
   public final SliderSetting fallDistance = new SliderSetting(this, "Дистанция падения", 4.0F, 3.0F, 15.0F, 0.5F)
      .setVisible(() -> this.mlgWater.getValue());
   public final BindSetting webKey = new BindSetting(this, "Бинд паутины", -1);
   public final BindSetting flintKey = new BindSetting(this, "Бинд зажигалки", -1);
   public final BooleanSetting autoHead = new BooleanSetting(this, "Авто-голова (UHC)", false);
   public final SliderSetting headHealth = new SliderSetting(this, "HP для головы", 12.0F, 2.0F, 20.0F, 1.0F)
      .setVisible(() -> this.autoHead.getValue());

   private long actionTimer = 0L;
   private int prevSlot = -1;
   private long pickupAt = 0L;
   private boolean waitingLavaPickup = false;

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null) {
         return;
      }

      long now = System.currentTimeMillis();
      if (this.waitingLavaPickup && now >= this.pickupAt) {
         this.waitingLavaPickup = false;
         int bucketSlot = findHotbarItem(class_1802.field_8550);
         if (bucketSlot != -1) {
            int old = mc.field_1724.method_31548().method_67532();
            mc.field_1724.method_31548().method_61496(bucketSlot);
            mc.field_1761.method_2919(mc.field_1724, class_1268.field_5808);
            mc.field_1724.method_31548().method_61496(this.prevSlot != -1 ? this.prevSlot : old);
            this.prevSlot = -1;
         }
         return;
      }

      if ((this.lavaKey.getValue() > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(mc.method_22683().method_4490(), this.lavaKey.getValue()) == 1) && (System.currentTimeMillis() - this.actionTimer >= 150L)) {
         int lavaSlot = findHotbarItem(class_1802.field_8187);
         if (lavaSlot != -1) {
            this.prevSlot = mc.field_1724.method_31548().method_67532();
            mc.field_1724.method_31548().method_61496(lavaSlot);
            mc.field_1761.method_2919(mc.field_1724, class_1268.field_5808);
            this.actionTimer = System.currentTimeMillis();
            if (this.autoPickupLava.getValue()) {
               this.waitingLavaPickup = true;
               this.pickupAt = now + this.lavaPickupDelay.getValue().longValue();
            } else {
               mc.field_1724.method_31548().method_61496(this.prevSlot);
               this.prevSlot = -1;
            }
            return;
         }
      }

      if (this.mlgWater.getValue() && mc.field_1724.field_6017 >= this.fallDistance.getValue() && !mc.field_1724.method_24828()) {
         int waterSlot = findHotbarItem(class_1802.field_8705);
         if (waterSlot != -1 && (System.currentTimeMillis() - this.actionTimer >= 200L)) {
            int old = mc.field_1724.method_31548().method_67532();
            mc.field_1724.method_31548().method_61496(waterSlot);
            mc.field_1761.method_2919(mc.field_1724, class_1268.field_5808);
            mc.field_1724.method_31548().method_61496(old);
            this.actionTimer = System.currentTimeMillis();
            return;
         }
      }

      if ((this.webKey.getValue() > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(mc.method_22683().method_4490(), this.webKey.getValue()) == 1) && (System.currentTimeMillis() - this.actionTimer >= 150L)) {
         useHotbarOnce(class_1802.field_8786);
         this.actionTimer = System.currentTimeMillis();
         return;
      }

      if ((this.flintKey.getValue() > 0 && org.lwjgl.glfw.GLFW.glfwGetKey(mc.method_22683().method_4490(), this.flintKey.getValue()) == 1) && (System.currentTimeMillis() - this.actionTimer >= 150L)) {
         useHotbarOnce(class_1802.field_8884);
         this.actionTimer = System.currentTimeMillis();
         return;
      }

      if (this.autoHead.getValue() && mc.field_1724.method_6032() <= this.headHealth.getValue() && (System.currentTimeMillis() - this.actionTimer >= 500L)) {
         int headSlot = findHotbarItem(class_1802.field_8575);
         if (headSlot != -1) {
            int old = mc.field_1724.method_31548().method_67532();
            mc.field_1724.method_31548().method_61496(headSlot);
            mc.field_1761.method_2919(mc.field_1724, class_1268.field_5808);
            mc.field_1724.method_31548().method_61496(old);
            this.actionTimer = System.currentTimeMillis();
         }
      }
   }

   private static void useHotbarOnce(class_1792 item) {
      int slot = findHotbarItem(item);
      if (slot != -1 && mc.field_1724 != null && mc.field_1761 != null) {
         int old = mc.field_1724.method_31548().method_67532();
         mc.field_1724.method_31548().method_61496(slot);
         mc.field_1761.method_2919(mc.field_1724, class_1268.field_5808);
         mc.field_1724.method_31548().method_61496(old);
      }
   }

   private static int findHotbarItem(class_1792 item) {
      if (mc.field_1724 == null) {
         return -1;
      }
      for (int i = 0; i < 9; i++) {
         class_1799 stack = mc.field_1724.method_31548().method_5438(i);
         if (!stack.method_7960() && stack.method_7909() == item) {
            return i;
         }
      }
      return -1;
   }
}
