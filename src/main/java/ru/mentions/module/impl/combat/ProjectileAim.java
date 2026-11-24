package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1309;
import net.minecraft.class_1799;
import net.minecraft.class_243;
import net.minecraft.class_3532;
import ru.mentions.manager.event_impl.EventDisplay;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.MultiBooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.module.impl.player.ClickHelper;
import ru.mentions.utils.aura.AimSmoothing;
import ru.mentions.utils.aura.GCDUtil;

@ModuleInfo(
   name = "Projectile Aim",
   desc = "Плавно наводить снаряды (лук, арбалет, трезубец, жемчуг и т.д.) на цель",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class ProjectileAim extends Module {
   public SliderSetting distance = new SliderSetting(this, "Дистанция", 8.0F, 2.0F, 24.0F, 0.5F);
   public SliderSetting fov = new SliderSetting(this, "Fov", 90.0F, 10.0F, 180.0F, 1.0F);
   public SliderSetting speed = new SliderSetting(this, "Скорость X", 0.09F, 0.01F, 0.3F, 0.01F);
   public SliderSetting speed2 = new SliderSetting(this, "Скорость Y", 0.05F, 0.0F, 0.25F, 0.01F);
   public SliderSetting assistStrength = new SliderSetting(this, "Сила аима", 75.0F, 0.0F, 100.0F, 1.0F);
   public SliderSetting maxTurnSpeed = new SliderSetting(this, "Макс. поворот (град/с)", 240.0F, 30.0F, 720.0F, 5.0F);
   public SliderSetting deadZone = new SliderSetting(this, "Мёртвая зона", 0.25F, 0.0F, 5.0F, 0.05F);
   public SliderSetting verticalFreedom = new SliderSetting(this, "Вертикальная свобода", 3.0F, 0.0F, 15.0F, 0.1F);
   public SliderSetting lead = new SliderSetting(this, "Упреждение (тики)", 2.0F, 0.0F, 10.0F, 0.5F);
   public ModeSetting targetPoint = new ModeSetting(this, "Точка прицела", "Ближайшая", "Голова", "Тело", "Центр");
   public BooleanSetting pitchAssist = new BooleanSetting(this, "Вертикальный аим", true);
   public BooleanSetting throughWalls = new BooleanSetting(this, "Сквозь стены", false);
   public BooleanSetting onlyWhileUsing = new BooleanSetting(this, "Только при использовании", false);
   public BooleanSetting requireProjectile = new BooleanSetting(this, "Только снаряды", true);
   public MultiBooleanSetting targets = new MultiBooleanSetting(
      this,
      "Кого наводить",
      new BooleanSetting("Игроков", true),
      new BooleanSetting("Голых игроков", true),
      new BooleanSetting("Мобов", false),
      new BooleanSetting("Друзей", false)
   );
   private class_1309 currentTarget;
   private long lastFrameNanos;

   @EventHandler
   public void onUpdate(EventUpdate event) {
      this.currentTarget = this.findTarget();
   }

   @EventHandler
   public void onDisplay(EventDisplay event) {
      if (!this.canAim() || this.currentTarget == null || !this.currentTarget.method_5805()) {
         return;
      }

      long now = System.nanoTime();
      float dt = this.lastFrameNanos == 0L ? 0.016F : Math.max(0.0F, Math.min(0.05F, (float)(now - this.lastFrameNanos) / 1.0E9F));
      this.lastFrameNanos = now;

      class_243 eyePos = mc.field_1724.method_33571();
      class_243 aimPos = CombatTargeting.getAimPosition(this.currentTarget, this.targetPoint.getValue());
      float leadTicks = this.lead.getValue();
      if (leadTicks > 0.0F) {
         aimPos = aimPos.method_1019(this.currentTarget.method_18798().method_1021((double)leadTicks));
      }

      class_243 diff = aimPos.method_1020(eyePos);
      float targetYaw = (float)Math.toDegrees(Math.atan2(-diff.field_1352, diff.field_1350));
      float targetPitch = (float)class_3532.method_15350(
         -Math.toDegrees(Math.atan2(diff.field_1351, Math.hypot(diff.field_1352, diff.field_1350))), -90.0, 90.0
      );
      float currentYaw = mc.field_1724.method_36454();
      float currentPitch = mc.field_1724.method_36455();
      float yawDelta = class_3532.method_15393(targetYaw - currentYaw);
      float pitchDelta = targetPitch - currentPitch;

      float strength = this.assistStrength.getValue() / 100.0F;
      if (strength <= 0.0F) {
         return;
      }

      float moveYaw = AimSmoothing.step(yawDelta, this.speed.getValue() * strength, dt, this.maxTurnSpeed.getValue(), this.deadZone.getValue());
      float pitchZone = Math.max(this.deadZone.getValue(), this.verticalFreedom.getValue());
      float movePitch = this.pitchAssist.getValue()
         ? AimSmoothing.step(pitchDelta, this.speed2.getValue() * strength, dt, this.maxTurnSpeed.getValue(), pitchZone)
         : 0.0F;

      float appliedYaw = GCDUtil.getSensitivity(moveYaw);
      float appliedPitch = this.pitchAssist.getValue() ? GCDUtil.getSensitivity(movePitch) : 0.0F;
      if (Math.abs(appliedYaw) > 1.0E-4F) {
         mc.field_1724.method_36456(currentYaw + appliedYaw);
      }

      if (this.pitchAssist.getValue() && Math.abs(appliedPitch) > 1.0E-4F) {
         float newPitch = class_3532.method_15363(currentPitch + appliedPitch, -90.0F, 90.0F);
         mc.field_1724.method_36457(newPitch);
      }
   }

   private class_1309 findTarget() {
      class_1309 target = CombatTargeting.getTarget(
         this.distance.getValue(),
         this.targets.getValue("Игроков"),
         this.targets.getValue("Мобов"),
         this.targets.getValue("Друзей"),
         this.throughWalls.getValue(),
         this.targets.getValue("Голых игроков")
      );
      if (target == null) {
         return null;
      }

      class_243 eyePos = mc.field_1724.method_33571();
      class_243 lookVec = mc.field_1724.method_5828(1.0F).method_1029();
      class_243 aimPos = CombatTargeting.getAimPosition(target, this.targetPoint.getValue());
      class_243 to = aimPos.method_1020(eyePos).method_1029();
      double dot = class_3532.method_15350(lookVec.method_1026(to), -1.0, 1.0);
      double angle = Math.toDegrees(Math.acos(dot));
      return angle <= (double)(this.fov.getValue() / 2.0F) ? target : null;
   }

   private boolean canAim() {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1755 != null) {
         return false;
      }

      if (ClickHelper.isActionActive()) {
         return false;
      }

      if (this.onlyWhileUsing.getValue() && !mc.field_1724.method_6115()) {
         return false;
      }

      if (this.requireProjectile.getValue() && !this.isHoldingProjectile()) {
         return false;
      }

      return true;
   }

   private boolean isHoldingProjectile() {
      class_1799 main = mc.field_1724.method_6047();
      class_1799 off = mc.field_1724.method_6079();
      return CombatTargeting.isProjectileItem(main) || CombatTargeting.isProjectileItem(off);
   }

   @Override
   protected void onDisable() {
      this.currentTarget = null;
      this.lastFrameNanos = 0L;
   }
}
