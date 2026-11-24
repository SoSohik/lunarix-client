package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1268;
import net.minecraft.class_1309;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.MultiBooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.aura.UAttack;
import ru.mentions.utils.other.TimerUtil;

@ModuleInfo(
   name = "Stun Slam",
   desc = "Автоматический прыжок и удар булавой по цели для оглушения",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class StunSlam extends Module {
   public SliderSetting range = new SliderSetting(this, "Дистанция", 3.5F, 2.0F, 6.0F, 0.1F);
   public SliderSetting jumpCooldown = new SliderSetting(this, "Кулдаун прыжка (мс)", 600.0F, 200.0F, 1500.0F, 50.0F);
   public SliderSetting attackCooldown = new SliderSetting(this, "Кулдаун удара", 0.9F, 0.5F, 1.0F, 0.05F);
   public BooleanSetting requireMace = new BooleanSetting(this, "Только с булавой", true);
   public BooleanSetting throughWalls = new BooleanSetting(this, "Сквозь стены", false);
   public MultiBooleanSetting targets = new MultiBooleanSetting(
      this,
      "Кого бить",
      new BooleanSetting("Игроков", true),
      new BooleanSetting("Голых игроков", true),
      new BooleanSetting("Мобов", false),
      new BooleanSetting("Друзей", false)
   );
   private final TimerUtil jumpTimer = new TimerUtil();
   private boolean hasSlammed;
   private boolean jumped;

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.field_1724 == null || mc.field_1687 == null) {
         return;
      }

      class_1309 target = CombatTargeting.getTarget(
         this.range.getValue(),
         this.targets.getValue("Игроков"),
         this.targets.getValue("Мобов"),
         this.targets.getValue("Друзей"),
         this.throughWalls.getValue(),
         this.targets.getValue("Голых игроков")
      );

      if (this.requireMace.getValue() && !AimBot.isHoldingMace(mc.field_1724)) {
         this.resetState();
         return;
      }

      boolean onGround = mc.field_1724.method_24828();
      if (onGround) {
         this.hasSlammed = false;
         this.jumped = false;
         if (target != null && this.attackReady() && this.jumpTimer.finished(this.jumpCooldown.getValue().longValue())) {
            mc.field_1724.method_6043();
            this.jumped = true;
            this.jumpTimer.reset();
         }
         return;
      }

      if (target == null) {
         return;
      }

      double vy = mc.field_1724.method_18798().field_1351;
      boolean falling = vy < -0.05 || mc.field_1724.field_6017 > 0.0;
      if (!this.hasSlammed && this.jumped && falling && this.attackReady() && mc.field_1724.method_5739(target) <= (double)this.range.getValue().floatValue()) {
         UAttack.useEntity(target, null, null, class_1268.field_5808, false);
         this.hasSlammed = true;
      }
   }

   private boolean attackReady() {
      return mc.field_1724.method_7261(0.0F) >= this.attackCooldown.getValue() && UAttack.msCooldownReached();
   }

   private void resetState() {
      this.hasSlammed = false;
      this.jumped = false;
   }

   @Override
   protected void onDisable() {
      this.resetState();
   }
}
