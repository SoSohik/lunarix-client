package ru.mentions.module.impl.movement;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_243;
import net.minecraft.class_2708;
import net.minecraft.class_2824;
import net.minecraft.class_2828;
import net.minecraft.class_2828.class_2830;
import net.minecraft.class_2828.class_2831;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.event_impl.MotionEvent;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.utils.math.ChatUtils;
import ru.mentions.utils.other.Instance;

@ModuleInfo(
   name = "Air Stuck",
   category = Category.MOVEMENT,
   desc = "Заморозка в воздухе (SkyCore / Packet / Vanilla / WexSide)"
)
@Environment(EnvType.CLIENT)
public class AirStuck extends Module {
   private static final long KICK_PROTECTION_NANOS = 28_000_000_000L;

   public final ModeSetting mode = new ModeSetting(this, "Режим", "SkyCore", "SkyCore", "Packet", "Vanilla", "WexSide");
   public final BooleanSetting onlyAir = new BooleanSetting(this, "Только в воздухе", true);
   public final BooleanSetting catchPeak = (BooleanSetting)new BooleanSetting(this, "Ловить пик", true)
      .setVisible(() -> this.mode.is("SkyCore"));
   public final BooleanSetting keepAlive360 = (BooleanSetting)new BooleanSetting(this, "360 Keep-Alive", true)
      .setVisible(() -> this.mode.is("SkyCore"));
   public final BooleanSetting kickProtect = (BooleanSetting)new BooleanSetting(this, "Защита от кика", false)
      .setVisible(() -> this.mode.is("Vanilla") || this.mode.is("Packet"));

   private boolean frozen;
   private class_243 frozenPos;
   private double peakY = Double.NaN;
   private boolean pendingPearlResync;
   private boolean sendingSilent;

   private class_243 savedVelocity = class_243.field_1353;
   private long enableTimeNanos;

   public static AirStuck getInstance() {
      return Instance.get(AirStuck.class);
   }

   @Override
   public void onEnable() {
      this.frozenPos = null;
      this.pendingPearlResync = false;
      this.sendingSilent = false;
      this.enableTimeNanos = System.nanoTime();
      if (mc.field_1724 == null) {
         this.frozen = false;
         return;
      }

      if (this.mode.is("Vanilla")) {
         this.savedVelocity = mc.field_1724.method_18798();
         if (!this.onlyAir.getValue() || !mc.field_1724.method_24828()) {
            mc.field_1724.method_5875(true);
            this.frozen = true;
         } else {
            this.frozen = false;
         }
         return;
      }

      if (this.mode.is("SkyCore")) {
         if (this.catchPeak.getValue()) {
            this.peakY = !mc.field_1724.method_24828() ? mc.field_1724.method_23318() : Double.NaN;
            this.frozen = false;
         } else {
            this.frozen = true;
            this.freezeAtCurrentPos();
         }
      } else {
         this.frozen = !this.onlyAir.getValue() || !mc.field_1724.method_24828();
      }
   }

   @Override
   public void onDisable() {
      if (mc.field_1724 != null) {
         if (this.mode.is("Vanilla")) {
            mc.field_1724.method_5875(false);
            if (!this.onlyAir.getValue() || !mc.field_1724.method_24828()) {
               mc.field_1724.method_18800(this.savedVelocity.field_1352, this.savedVelocity.field_1351, this.savedVelocity.field_1350);
            }
         }
      }
      this.frozen = false;
      this.frozenPos = null;
      this.pendingPearlResync = false;
      this.peakY = Double.NaN;
   }

   private void freezeAtCurrentPos() {
      if (mc.field_1724 != null) {
         this.frozenPos = new class_243(mc.field_1724.method_23317(), mc.field_1724.method_23318(), mc.field_1724.method_23321());
         mc.field_1724.method_18800(0.0, 0.0, 0.0);
         mc.field_1724.field_6017 = 0.0;
      }
   }

   private void send360Full(float yaw, float pitch) {
      if (this.frozenPos == null || mc.field_1724 == null || mc.method_1562() == null) {
         return;
      }
      this.sendingSilent = true;
      try {
         mc.method_1562().method_52787(new class_2830(
            this.frozenPos.field_1352,
            this.frozenPos.field_1351,
            this.frozenPos.field_1350,
            yaw,
            pitch,
            false,
            mc.field_1724.field_5976
         ));
      } finally {
         this.sendingSilent = false;
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null) {
         return;
      }

      if ((this.mode.is("Vanilla") || this.mode.is("Packet")) && this.kickProtect.getValue()) {
         if (System.nanoTime() - this.enableTimeNanos >= KICK_PROTECTION_NANOS) {
            ChatUtils.addChatMessage("§c[AirStuck] Автоматически выключен (защита от кика)");
            this.setEnabled(false);
            return;
         }
      }

      if (this.mode.is("SkyCore")) {
         if (this.pendingPearlResync) {
            this.pendingPearlResync = false;
            this.frozenPos = null;
            this.peakY = Double.NaN;
            this.frozen = !this.catchPeak.getValue();
            if (this.frozen) {
               this.freezeAtCurrentPos();
            }
            return;
         }

         if (this.frozen) {
            if (this.frozenPos == null) {
               this.freezeAtCurrentPos();
            } else {
               mc.field_1724.method_18800(0.0, 0.0, 0.0);
               mc.field_1724.field_6017 = 0.0;
               mc.field_1724.method_5814(this.frozenPos.field_1352, this.frozenPos.field_1351, this.frozenPos.field_1350);
            }
         }

         if (this.catchPeak.getValue()) {
            double y = mc.field_1724.method_23318();
            if (mc.field_1724.method_24828()) {
               this.peakY = Double.NaN;
               this.frozen = false;
               this.frozenPos = null;
            } else if (!this.frozen) {
               if (Double.isNaN(this.peakY)) {
                  this.peakY = y;
               } else if (y > this.peakY) {
                  this.peakY = y;
               } else if (y < this.peakY) {
                  this.frozen = true;
                  this.freezeAtCurrentPos();
               }
            }
         }
         return;
      }

      boolean inAir = !this.onlyAir.getValue() || !mc.field_1724.method_24828();
      this.frozen = inAir;
      if (inAir) {
         mc.field_1724.method_18800(0.0, 0.0, 0.0);
         if (this.mode.is("Vanilla")) {
            mc.field_1724.method_5875(true);
         }
      } else if (this.mode.is("Vanilla")) {
         mc.field_1724.method_5875(false);
      }
   }

   @EventHandler
   public void onMotion(MotionEvent eventMotion) {
      if (mc.field_1724 == null) {
         return;
      }
      if (this.mode.is("Packet") && (!this.onlyAir.getValue() || !mc.field_1724.method_24828())) {
         eventMotion.ground(false);
      }
   }

   @EventHandler
   public void onPacket(EventPacket e) {
      if (mc.field_1724 == null || this.sendingSilent) {
         return;
      }

      if (!e.isSend()) {
         if (this.mode.is("SkyCore") && e.getPacket() instanceof class_2708) {
            this.frozen = false;
            this.frozenPos = null;
            this.peakY = Double.NaN;
            this.pendingPearlResync = true;
         }
         return;
      }

      if (this.mode.is("SkyCore")) {
         if (!this.frozen) {
            return;
         }
         if (e.getPacket() instanceof class_2824) {
            if (this.keepAlive360.getValue() && this.frozenPos != null) {
               this.send360Full(mc.field_1724.method_36454(), mc.field_1724.method_36455());
            }
         } else if (e.getPacket() instanceof class_2828 movePkt) {
            e.cancel();
            if (this.keepAlive360.getValue() && this.frozenPos != null) {
               this.send360Full(
                  movePkt.method_12271(mc.field_1724.method_36454()),
                  movePkt.method_12270(mc.field_1724.method_36455())
               );
            }
         }
         return;
      }

      if (this.mode.is("Packet")) {
         if ((!this.onlyAir.getValue() || !mc.field_1724.method_24828()) && e.getPacket() instanceof class_2828) {
            e.cancel();
         }
         return;
      }

      if (this.mode.is("WexSide")) {
         if ((!this.onlyAir.getValue() || !mc.field_1724.method_24828()) && e.getPacket() instanceof class_2828 && !(e.getPacket() instanceof class_2831)) {
            e.cancel();
         }
      }
   }

   public boolean isFrozen() {
      return this.isEnabled() && this.frozen;
   }
}
