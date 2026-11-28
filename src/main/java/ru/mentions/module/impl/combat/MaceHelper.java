package ru.mentions.module.impl.combat;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import net.minecraft.class_746;
import ru.mentions.Client;
import ru.mentions.manager.event_impl.EventMoveInput;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.event_impl.WorldLoadEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.module.impl.utils.FakePlayer;
import ru.mentions.utils.aura.AutoMace;
import ru.mentions.utils.other.Instance;

@ModuleInfo(
   name = "MaceHelper",
   desc = "Авто-комбо: Wind Charge -> прыжок -> булава -> удар по цели",
   category = Category.COMBAT
)
@Environment(EnvType.CLIENT)
public class MaceHelper extends Module {
   public SliderSetting targetRange = new SliderSetting(this, "Дистанция поиска", 12.0F, 4.0F, 16.0F, 0.5F);
   public SliderSetting triggerRange = new SliderSetting(this, "Дистанция активации", 4.0F, 2.0F, 6.0F, 0.1F);
   public SliderSetting attackRange = new SliderSetting(this, "Дистанция удара", 3.5F, 2.5F, 6.0F, 0.1F);
   public SliderSetting jumpDelay = new SliderSetting(this, "Задержка прыжка", 1.0F, 0.0F, 3.0F, 1.0F);
   public BooleanSetting useWindCharge = new BooleanSetting(this, "Wind Charge", true);
   private final AutoMace engine = new AutoMace();

   public static MaceHelper getInstance() {
      return Instance.get(MaceHelper.class);
   }

   public boolean isSequenceActive() {
      return this.engine.isActive();
   }

   @EventHandler
   public void onEvent(EventUpdate e) {
      if (mc.field_1724 == null || mc.field_1687 == null) {
         return;
      }

      this.engine.setUseWindCharge(this.useWindCharge.getValue());
      this.engine.tick(this.getNearbyTarget(), this.triggerRange.getValue(), this.attackRange.getValue(), this.jumpDelay.getValue().intValue());
   }

   @EventHandler
   public void onMoveInput(EventMoveInput e) {
      if (this.engine.shouldStopMovement()) {
         e.setDirectionalLow(false, false, false, false);
      }
   }

   private class_1309 getNearbyTarget() {
      if (AttackAura.target != null && AttackAura.target.method_5805()) {
         return AttackAura.target;
      } else if (FakePlayer.fakePlayer != null
         && FakePlayer.fakePlayer.method_5805()
         && mc.field_1724.method_5739(FakePlayer.fakePlayer) <= this.targetRange.getValue()) {
         return FakePlayer.fakePlayer;
      } else {
         class_1309 closest = null;
         double closestDist = Double.MAX_VALUE;

         for (class_1297 entity : mc.field_1687.method_18112()) {
            if (entity instanceof class_1309 && !(entity instanceof class_746) && entity.method_5805()) {
               if (entity instanceof class_1657) {
                  class_1657 p = (class_1657)entity;
                  if (AntiBot.getInstance().isBot(p) || Client.get().friendManager().isFriend(p.method_5477().getString())) {
                     continue;
                  }
               }

               double dist = (double)mc.field_1724.method_5739(entity);
               if (dist <= (double)this.targetRange.getValue().floatValue() && dist < closestDist) {
                  closestDist = dist;
                  closest = (class_1309)entity;
               }
            }
         }

         return closest;
      }
   }

   @EventHandler
   private void onWorldLoad(WorldLoadEvent event) {
      this.engine.reset();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.engine.onDisable();
   }
}
