package ru.mentions.module.impl.pasted;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1268;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1675;
import net.minecraft.class_238;
import net.minecraft.class_239;
import net.minecraft.class_243;
import net.minecraft.class_3966;
import net.minecraft.class_239.class_240;
import ru.mentions.Client;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.aura.TriggerUAttack;
import ru.mentions.utils.math.ServerUtil;

@ModuleInfo(
   name = "Trigger Bot",
   desc = "Pasted:systemdlc | Автоматический удар при наведении на цель из System DLC",
   category = Category.PASTED
)
@Environment(EnvType.CLIENT)
public class TriggerBotSystem extends Module {
   public final ModeSetting attackMode = new ModeSetting(this, "Режим атаки", "Обычный");
   public final ModeSetting hitConditions = new ModeSetting(this, "Условия удара", "Только криты", "Обычный");
   public final BooleanSetting weaponOnly = new BooleanSetting(this, "Только с оружием", true);
   public final SliderSetting reach = new SliderSetting(this, "Дистанция", 3.0F, 1.0F, 6.0F, 0.1F);
   public final BooleanSetting throughEntities = new BooleanSetting(this, "Сквозь сущностей", false);
   public final BooleanSetting customCooldown = new BooleanSetting(this, "Кастомный кд", false);
   public final SliderSetting customCooldownPercent = new SliderSetting(this, "Процент кд", 100.0F, 0.0F, 100.0F, 5.0F)
      .setVisible(() -> this.customCooldown.getValue());
   public final BooleanSetting tpsSync = new BooleanSetting(this, "Синхронизация TPS", false);
   public final BooleanSetting comboLunge = new BooleanSetting(this, "Комбо выпад", false);

   private boolean fallStateValid;
   private boolean fallStateFlag;
   private int lastFallTick = -1;
   private double lastFallY;

   @Override
   protected void onDisable() {
      this.fallStateValid = false;
      this.fallStateFlag = false;
      this.lastFallTick = -1;
      this.lastFallY = 0.0;
   }

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.field_1724 != null && mc.field_1687 != null && mc.field_1761 != null) {
         int tick = mc.field_1724.field_6012;
         if (!this.fallStateValid || this.lastFallTick != tick) {
            double curY = mc.field_1724.method_23318();
            boolean flag = (!this.fallStateValid || tick != this.lastFallTick + 1) ? false : (this.lastFallY <= curY);
            this.fallStateFlag = flag;
            this.fallStateValid = true;
            this.lastFallTick = tick;
            this.lastFallY = curY;
         }

         if (mc.field_1755 == null) {
            if (!mc.field_1761.method_2923()) {
               if (!mc.field_1724.method_6115()) {
                  if (!this.weaponOnly.getValue() || this.isHoldingWeapon()) {
                     class_1309 target = this.resolveRayTarget();
                     if (target != null && target.method_5805() && target != mc.field_1724) {
                        String name = target.method_5477().getString();
                        if (!Client.get().friendManager().isFriend(name)) {
                           if (!((double)mc.field_1724.method_5739(target) > (double)this.reach.getValue())) {
                              if (this.hitConditions.is("Только криты")) {
                                 boolean onGround = mc.field_1724.method_24828();
                                 double velY = mc.field_1724.method_18798().field_1351;
                                 double fallDist = mc.field_1724.field_6017;
                                 boolean inLava = mc.field_1724.method_5869();
                                 boolean riding = mc.field_1724.method_5799();
                                 boolean inWater = mc.field_1724.method_5771();

                                 // System DLC exact tick and fall criteria
                                 boolean isFalling = !onGround && !inLava && !riding && !inWater
                                    && !this.fallStateFlag
                                    && (velY < -0.05 || fallDist > 0.0);
                                 if (!isFalling) {
                                    return;
                                 }
                              }

                              float progress = mc.field_1724.method_7261(0.0F);
                              float needed = this.customCooldown.getValue() ? (this.customCooldownPercent.getValue() / 100.0F) : 0.95F;
                              if (this.tpsSync.getValue()) {
                                 float tps = ServerUtil.TPS;
                                 if (tps > 0.0F && tps < 20.0F) {
                                    needed = Math.min(1.0F, needed * (20.0F / tps));
                                 }
                              }

                              if (!(progress < needed)) {
                                 mc.field_1761.method_2918(mc.field_1724, target);
                                 mc.field_1724.method_6104(class_1268.field_5808);
                                 mc.field_1724.method_7350();
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private class_1309 resolveRayTarget() {
      if (this.throughEntities.getValue()) {
         float tickDelta = mc.method_61966().method_60637(true);
         class_243 eyeVec = mc.field_1724.method_5836(tickDelta);
         class_243 lookVec = mc.field_1724.method_5828(1.0F).method_1029();
         double reachDist = (double)this.reach.getValue();
         class_243 endVec = eyeVec.method_1019(lookVec.method_1021(reachDist));
         class_238 box = mc.field_1724.method_5829().method_18804(lookVec.method_1021(reachDist)).method_1014(1.0);
         class_3966 hit = class_1675.method_18075(
            mc.field_1724, eyeVec, endVec, box, x -> !x.method_7325() && x.method_5805() && x.method_5863(), reachDist * reachDist
         );
         if (hit != null && hit.method_17782() instanceof class_1309 living) {
            return living;
         }
      }

      class_239 hit = mc.field_1765;
      if (hit != null && hit.method_17783() == class_240.field_1331) {
         if (((class_3966)hit).method_17782() instanceof class_1309 target) {
            return target;
         }
      }
      return null;
   }

   private boolean isHoldingWeapon() {
      if (mc.field_1724 == null) {
         return false;
      } else {
         String name = mc.field_1724.method_6047().method_7909().toString().toLowerCase();
         return name.contains("sword") || name.contains("axe") || name.contains("mace");
      }
   }
}
