package ru.mentions.module.impl.player;

import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1268;
import net.minecraft.class_1747;
import net.minecraft.class_2338;
import net.minecraft.class_2350;
import net.minecraft.class_243;
import net.minecraft.class_2680;
import net.minecraft.class_3965;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.manager.rotation.Rotation;
import ru.mentions.manager.rotation.RotationProcess;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.client.ClientInteractionAccess;
import ru.mentions.utils.math.ChatUtils;

@ModuleInfo(
   name = "Auto Penis Builder",
   desc = "Автоматически строит фигуру из 5 блоков",
   category = Category.PLAYER
)
@Environment(EnvType.CLIENT)
public class AutoPenisBuilder extends Module {
   public final SliderSetting distance = new SliderSetting(this, "Дистанция", 2.0F, 1.0F, 4.0F, 1.0F);
   public final SliderSetting delay = new SliderSetting(this, "Задержка (мс)", 50.0F, 0.0F, 250.0F, 10.0F);
   public final ModeSetting facing = new ModeSetting(this, "Направление", "Auto", "Auto", "North", "South", "East", "West");
   public final BooleanSetting rotate = new BooleanSetting(this, "Ротация", true);

   private class_2338 origin;
   private class_2350 direction;
   private long nextPlaceTime;

   @Override
   public void onEnable() {
      this.origin = null;
      this.nextPlaceTime = 0L;
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.origin = null;
      RotationProcess.releaseRotation();
      super.onDisable();
   }

   @EventHandler
   public void onUpdate(EventUpdate event) {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1761 == null || mc.field_1755 != null) {
         return;
      }

      if (this.origin == null) {
         this.direction = this.resolveDirection();
         this.origin = mc.field_1724.method_24515().method_10079(this.direction, this.distance.getValue().intValue());
         while (this.origin.method_10264() > mc.field_1687.method_31607() && mc.field_1687.method_8320(this.origin.method_10074()).method_45474()) {
            this.origin = this.origin.method_10074();
         }
      }

      List<class_2338> shape = List.of(
         this.origin,
         this.origin.method_10093(this.direction.method_10170()),
         this.origin.method_10093(this.direction.method_10160()),
         this.origin.method_10084(),
         this.origin.method_10084().method_10084()
      );

      class_2338 targetPos = shape.stream()
         .filter(pos -> mc.field_1687.method_8320(pos).method_45474())
         .findFirst()
         .orElse(null);

      if (targetPos == null) {
         ChatUtils.addChatMessage("§aAutoPenisBuilder: готово");
         this.setEnabled(false);
         return;
      }

      if (System.currentTimeMillis() < this.nextPlaceTime) {
         return;
      }

      int blockSlot = this.findBlockSlot();
      if (blockSlot < 0) {
         ChatUtils.addChatMessage("§cAutoPenisBuilder: нет блоков в хотбаре");
         this.setEnabled(false);
         return;
      }

      class_3965 hitResult = this.findPlacement(targetPos);
      if (hitResult == null) {
         return;
      }

      if (this.rotate.getValue()) {
         class_243 delta = hitResult.method_17784().method_1020(mc.field_1724.method_33571());
         float yaw = (float)Math.toDegrees(Math.atan2(delta.field_1350, delta.field_1352)) - 90.0F;
         float pitch = (float)(-Math.toDegrees(Math.atan2(delta.field_1351, Math.hypot(delta.field_1352, delta.field_1350))));
         RotationProcess.update(new Rotation(yaw, pitch), 360.0F, 360.0F, 40.0F, 40.0F, 3, 50, false);
      }

      int previousSlot = mc.field_1724.method_31548().method_67532();
      mc.field_1724.method_31548().method_61496(blockSlot);
      ClientInteractionAccess.syncSelectedSlot(mc.field_1761);

      if (mc.field_1761.method_2896(mc.field_1724, class_1268.field_5808, hitResult).method_23665()) {
         mc.field_1724.method_6104(class_1268.field_5808);
      }

      mc.field_1724.method_31548().method_61496(previousSlot);
      ClientInteractionAccess.syncSelectedSlot(mc.field_1761);
      this.nextPlaceTime = System.currentTimeMillis() + this.delay.getValue().longValue();
   }

   private int findBlockSlot() {
      for (int i = 0; i < 9; i++) {
         if (mc.field_1724.method_31548().method_5438(i).method_7909() instanceof class_1747) {
            return i;
         }
      }
      return -1;
   }

   private class_3965 findPlacement(class_2338 pos) {
      for (class_2350 dir : class_2350.values()) {
         class_2338 neighbor = pos.method_10093(dir.method_10153());
         class_2680 state = mc.field_1687.method_8320(neighbor);
         if (!state.method_26215() && !state.method_45474()) {
            class_243 center = class_243.method_24953(neighbor);
            class_243 offset = class_243.method_24954(dir.method_62675()).method_1021(0.5);
            return new class_3965(center.method_1019(offset), dir, neighbor, false);
         }
      }
      return null;
   }

   private class_2350 resolveDirection() {
      if (this.facing.is("North")) return class_2350.field_11043;
      if (this.facing.is("South")) return class_2350.field_11035;
      if (this.facing.is("East")) return class_2350.field_11034;
      if (this.facing.is("West")) return class_2350.field_11039;
      return mc.field_1724.method_5735();
   }
}
