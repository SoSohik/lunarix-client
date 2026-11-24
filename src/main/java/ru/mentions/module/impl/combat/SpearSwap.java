package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1309;
import net.minecraft.class_1799;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.utils.notification.NotificationManager;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.MultiBooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.client.ClientInteractionAccess;
import ru.mentions.utils.other.TimerUtil;

@ModuleInfo(
   name = "Spear Swap",
   desc = "Автоматически меняет оружие на копьё/трезубец в бою",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class SpearSwap extends Module {
   public ModeSetting mode = new ModeSetting(this, "Режим", "При цели", "Всегда", "При атаке");
   public SliderSetting range = new SliderSetting(this, "Дистанция", 3.5F, 2.0F, 6.0F, 0.1F);
   public SliderSetting swapBackDelay = new SliderSetting(this, "Возврат (мс)", 400.0F, 50.0F, 2000.0F, 25.0F);
   public BooleanSetting onlyWithTarget = new BooleanSetting(this, "Только с целью", true);
   public BooleanSetting throughWalls = new BooleanSetting(this, "Сквозь стены", false);
   public BooleanSetting notify = new BooleanSetting(this, "Уведомлять", false);
   public MultiBooleanSetting targets = new MultiBooleanSetting(
      this,
      "Кого учитывать",
      new BooleanSetting("Игроков", true),
      new BooleanSetting("Голых игроков", true),
      new BooleanSetting("Мобов", false),
      new BooleanSetting("Друзей", false)
   );
   private final TimerUtil notifyTimer = new TimerUtil();
   private boolean swapped;
   private int previousSlot = -1;
   private int spearSlot = -1;
   private long swapTime;

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.field_1724 == null || mc.field_1687 == null) {
         return;
      }

      this.tickSwapBack();
      if (this.swapped || this.mode.is("При атаке")) {
         return;
      }

      boolean shouldSwap = this.mode.is("Всегда") || this.hasTarget();
      if (shouldSwap && !this.onlyWithTarget.getValue() || this.mode.is("Всегда")) {
         shouldSwap = true;
      }

      if (this.onlyWithTarget.getValue() && !this.hasTarget() && !this.mode.is("Всегда")) {
         return;
      }

      if (shouldSwap) {
         this.trySwap();
      }
   }

   @EventHandler
   public void onAttack(AttackEvent event) {
      if (!this.mode.is("При атаке") || mc.field_1724 == null || mc.field_1687 == null) {
         return;
      }

      if (this.hasTarget() || !this.onlyWithTarget.getValue()) {
         this.trySwap();
      }
   }

   private void trySwap() {
      int slot = CombatTargeting.findHotbar(CombatTargeting::isSpearItem);
      int current = mc.field_1724.method_31548().method_67532();
      class_1799 currentStack = mc.field_1724.method_31548().method_5438(current);
      if (slot == -1) {
         this.notifyMissing();
         return;
      }

      if (slot == current || CombatTargeting.isSpearItem(currentStack)) {
         return;
      }

      this.previousSlot = current;
      this.spearSlot = slot;
      this.swapped = true;
      this.swapTime = System.currentTimeMillis();
      mc.field_1724.method_31548().method_61496(slot);
      ClientInteractionAccess.syncSelectedSlot(mc.field_1761);
      AttackAura.stoptick = 2;
      if (this.notify.getValue() && this.notifyTimer.finished(1500L)) {
         NotificationManager.send("Spear Swap: копьё в руке", NotificationManager.Type.INFO, 1200L);
         this.notifyTimer.reset();
      }
   }

   private void tickSwapBack() {
      if (!this.swapped) {
         return;
      }

      if (System.currentTimeMillis() - this.swapTime >= this.swapBackDelay.getValue().longValue()) {
         this.restore();
      }
   }

   private void restore() {
      if (mc.field_1724 == null) {
         this.swapped = false;
         return;
      }

      if (this.previousSlot >= 0 && this.previousSlot < 9 && this.previousSlot != mc.field_1724.method_31548().method_67532()) {
         mc.field_1724.method_31548().method_61496(this.previousSlot);
         ClientInteractionAccess.syncSelectedSlot(mc.field_1761);
      }

      this.swapped = false;
      this.previousSlot = -1;
      this.spearSlot = -1;
   }

   private boolean hasTarget() {
      class_1309 target = CombatTargeting.getTarget(
         this.range.getValue(),
         this.targets.getValue("Игроков"),
         this.targets.getValue("Мобов"),
         this.targets.getValue("Друзей"),
         this.throughWalls.getValue(),
         this.targets.getValue("Голых игроков")
      );
      return target != null;
   }

   private void notifyMissing() {
      if (this.notify.getValue() && this.notifyTimer.finished(3000L)) {
         NotificationManager.send("Spear Swap: копьё не найдено в хотбаре", NotificationManager.Type.WARNING, 1500L);
         this.notifyTimer.reset();
      }
   }

   @Override
   protected void onDisable() {
      this.restore();
   }
}
