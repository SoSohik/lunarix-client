package ru.mentions.module.impl.misc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1657;
import net.minecraft.class_2663;
import ru.mentions.Client;
import ru.mentions.manager.event_impl.AttackEvent;
import ru.mentions.manager.event_impl.EventPacket;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.StringSetting;
import ru.mentions.module.impl.combat.AttackAura;

@ModuleInfo(
   name = "AutoEZ",
   desc = "Автоматически отправляет сообщение в чат после убийства игрока",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class AutoEZ extends Module {
   public final StringSetting message = new StringSetting(this, "Текст", "ez {name} lunarix on top");
   public final ru.mentions.module.api.settings.impl.SliderSetting delay = new ru.mentions.module.api.settings.impl.SliderSetting(this, "Задержка (мс)", 400.0F, 50.0F, 2000.0F, 50.0F);

   private static final long ATTACK_RECENCY_MILLIS = 7000L;
   private static final long DEATH_DEDUPLICATION_MILLIS = 10000L;
   private static final long OWN_DEATH_SUPPRESSION_MILLIS = 8000L;

   private final Map<Integer, Long> lastAttackMillisById = new HashMap<>();
   private final Map<Integer, String> playerNamesById = new HashMap<>();
   private final ConcurrentLinkedQueue<Integer> pendingDeathIds = new ConcurrentLinkedQueue<>();
   private final List<PendingMessage> pendingMessages = new ArrayList<>();
   private final Map<Integer, Long> lastMessageMillisById = new HashMap<>();
   private long ownDeathMillis;
   private boolean wasPlayerDead;

   @Override
   public void onEnable() {
      super.onEnable();
      this.clearMessageState();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.clearMessageState();
   }

   private void clearMessageState() {
      this.lastAttackMillisById.clear();
      this.playerNamesById.clear();
      this.pendingDeathIds.clear();
      this.pendingMessages.clear();
      this.lastMessageMillisById.clear();
      this.ownDeathMillis = 0L;
      this.wasPlayerDead = false;
   }

   @EventHandler
   public void onAttack(AttackEvent attackEvent) {
      if (mc.field_1724 != null && attackEvent.getTarget() != null) {
         class_1297 target = attackEvent.getTarget();
         if (target instanceof class_1657 player && player != mc.field_1724) {
            this.lastAttackMillisById.put(player.method_5628(), System.currentTimeMillis());
            this.playerNamesById.put(player.method_5628(), player.method_5477().getString());
         }
      }
   }

   @EventHandler
   public void onPacket(EventPacket packetEvent) {
      if (!packetEvent.isSend() && packetEvent.getPacket() instanceof class_2663 statusPacket) {
         if (statusPacket.method_11470() == 3 && mc.field_1687 != null && mc.field_1724 != null) {
            class_1297 entity = statusPacket.method_11469(mc.field_1687);
            if (entity != null) {
               if (entity == mc.field_1724) {
                  this.ownDeathMillis = System.currentTimeMillis();
                  this.pendingDeathIds.clear();
               } else if (entity instanceof class_1657) {
                  this.pendingDeathIds.add(entity.method_5628());
               }
            }
         }
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate updateEvent) {
      if (mc.field_1724 == null || mc.field_1687 == null) {
         this.clearMessageState();
         return;
      }

      // Also track target from AttackAura if it's currently focused
      AttackAura aura = AttackAura.get();
      if (aura != null && aura.isEnabled() && AttackAura.target instanceof class_1657 auraPlayer && auraPlayer != mc.field_1724) {
         this.lastAttackMillisById.put(auraPlayer.method_5628(), System.currentTimeMillis());
         this.playerNamesById.put(auraPlayer.method_5628(), auraPlayer.method_5477().getString());
      }

      long currentTime = System.currentTimeMillis();
      boolean isSelfDead = !mc.field_1724.method_5805() || mc.field_1724.method_6032() <= 0.0F;

      if (isSelfDead) {
         if (!this.wasPlayerDead) {
            this.ownDeathMillis = currentTime;
         }
         this.wasPlayerDead = true;
         this.pendingDeathIds.clear();
         this.pendingMessages.clear();
         this.lastAttackMillisById.clear();
         return;
      }

      this.wasPlayerDead = false;

      // Check entities health in world
      for (Map.Entry<Integer, Long> entry : this.lastAttackMillisById.entrySet()) {
         class_1297 entity = mc.field_1687.method_8469(entry.getKey());
         if (entity instanceof class_1657 victim && (!victim.method_5805() || victim.method_6032() <= 0.0F)) {
            this.pendingDeathIds.add(entry.getKey());
         }
      }

      Integer deadId;
      while ((deadId = this.pendingDeathIds.poll()) != null) {
         Long lastAttack = this.lastAttackMillisById.get(deadId);
         if (lastAttack != null && (currentTime - lastAttack) <= ATTACK_RECENCY_MILLIS) {
            Long lastSent = this.lastMessageMillisById.get(deadId);
            if (lastSent == null || (currentTime - lastSent) >= DEATH_DEDUPLICATION_MILLIS) {
               String victimName = this.playerNamesById.get(deadId);
               boolean isFriend = Client.get().friendManager() != null && Client.get().friendManager().isFriend(victimName);
               if (victimName != null && !isFriend) {
                  this.lastMessageMillisById.put(deadId, currentTime);
                  this.lastAttackMillisById.remove(deadId);
                  long waitMs = this.delay != null ? this.delay.getValue().longValue() : 400L;
                  this.pendingMessages.add(new PendingMessage(victimName, currentTime + waitMs));
               }
            }
         }
      }

      Iterator<PendingMessage> iterator = this.pendingMessages.iterator();
      while (iterator.hasNext()) {
         PendingMessage msg = iterator.next();
         if (currentTime >= msg.sendAt) {
            iterator.remove();
            if ((currentTime - this.ownDeathMillis) >= OWN_DEATH_SUPPRESSION_MILLIS) {
               this.sendMessage(msg.name);
            }
         }
      }

      this.lastAttackMillisById.entrySet().removeIf(entry -> (currentTime - entry.getValue()) > ATTACK_RECENCY_MILLIS);
      this.playerNamesById.keySet().removeIf(id -> !this.lastAttackMillisById.containsKey(id) && !this.lastMessageMillisById.containsKey(id));
      this.lastMessageMillisById.entrySet().removeIf(entry -> (currentTime - entry.getValue()) > DEATH_DEDUPLICATION_MILLIS);
   }

   private void sendMessage(String victimName) {
      if (mc.field_1724 != null && mc.field_1724.field_3944 != null) {
         String text = this.message.getValue();
         if (text != null && !text.isBlank()) {
            text = text.replace("{name}", victimName);
            try {
               if (text.startsWith("/")) {
                  mc.field_1724.field_3944.method_45730(text.substring(1));
               } else {
                  mc.field_1724.field_3944.method_45729(text);
               }
            } catch (Exception e) {
               e.printStackTrace();
            }
         }
      }
   }

   private record PendingMessage(String name, long sendAt) {
   }
}
