package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1309;
import net.minecraft.class_304;
import net.minecraft.class_3675;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.MultiBooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.other.TimerUtil;

@ModuleInfo(
   name = "Shift Tap",
   desc = "Автоматически тапает Shift для сброса спринта/замедления при атаке",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class ShiftTap extends Module {
   public ModeSetting mode = new ModeSetting(this, "Режим", "При атаке", "При цели", "Всегда");
   public SliderSetting range = new SliderSetting(this, "Дистанция", 3.5F, 2.0F, 6.0F, 0.1F);
   public SliderSetting tapTicks = new SliderSetting(this, "Тиков нажатия", 2.0F, 1.0F, 10.0F, 1.0F);
   public SliderSetting cooldown = new SliderSetting(this, "Кулдаун (мс)", 250.0F, 50.0F, 1000.0F, 10.0F);
   public BooleanSetting onlyWithTarget = new BooleanSetting(this, "Только с целью", true);
   public BooleanSetting throughWalls = new BooleanSetting(this, "Сквозь стены", false);
   public MultiBooleanSetting targets = new MultiBooleanSetting(
      this,
      "Кого учитывать",
      new BooleanSetting("Игроков", true),
      new BooleanSetting("Голых игроков", true),
      new BooleanSetting("Мобов", false),
      new BooleanSetting("Друзей", false)
   );
   private final TimerUtil timer = new TimerUtil();
   private int sneakTicks;
   private boolean forced;

   @EventHandler
   public void onAttack(AttackEvent event) {
      if (this.mode.is("При атаке") && this.timer.finished(this.cooldown.getValue().longValue())) {
         this.triggerTap();
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1690 == null || mc.field_1690.field_1832 == null) {
         return;
      }

      class_304 sneakKey = mc.field_1690.field_1832;
      if (this.forced) {
         boolean realPressed = mc.method_22683() != null && class_3675.method_15987(mc.method_22683(), sneakKey.method_1429().method_1444());
         if (this.sneakTicks > 0) {
            sneakKey.method_23481(true);
            this.sneakTicks--;
         } else {
            sneakKey.method_23481(realPressed);
            this.forced = false;
         }
         return;
      }

      if (this.mode.is("При цели") && this.onlyWithTarget.getValue() && this.timer.finished(this.cooldown.getValue().longValue())) {
         class_1309 target = CombatTargeting.getTarget(
            this.range.getValue(),
            this.targets.getValue("Игроков"),
            this.targets.getValue("Мобов"),
            this.targets.getValue("Друзей"),
            this.throughWalls.getValue(),
            this.targets.getValue("Голых игроков")
         );
         if (target != null) {
            this.triggerTap();
         }
      } else if (this.mode.is("Всегда") && this.timer.finished(this.cooldown.getValue().longValue())) {
         this.triggerTap();
      }
   }

   private void triggerTap() {
      this.sneakTicks = this.tapTicks.getValue().intValue();
      this.forced = true;
      this.timer.reset();
   }

   @Override
   protected void onDisable() {
      this.forced = false;
      this.sneakTicks = 0;
      if (mc.field_1690 != null && mc.field_1690.field_1832 != null && mc.method_22683() != null) {
         boolean realPressed = class_3675.method_15987(mc.method_22683(), mc.field_1690.field_1832.method_1429().method_1444());
         mc.field_1690.field_1832.method_23481(realPressed);
      }
   }
}
