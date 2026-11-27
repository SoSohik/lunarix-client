package ru.mentions.module.impl.misc;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1309;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BindSetting;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.module.impl.combat.AttackAura;
import ru.mentions.utils.math.ChatUtils;
import ru.mentions.utils.math.TimerUtil;

@ModuleInfo(
   name = "Replay",
   desc = "Записывает последние 30-60с до убийства и 10с после, с меню просмотра",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class Replay extends Module {
   public final SliderSetting preKillSeconds = new SliderSetting(this, "До убийства (сек)", 45.0F, 30.0F, 60.0F, 5.0F);
   public final SliderSetting postKillSeconds = new SliderSetting(this, "После убийства (сек)", 10.0F, 5.0F, 20.0F, 1.0F);
   public final BooleanSetting openMenuBtn = new BooleanSetting(this, "Открыть меню реплеев", false);
   public final BindSetting openMenuKey = new BindSetting(this, "Бинд меню реплеев", -1);

   private final Deque<ReplayFrame> ringBuffer = new ArrayDeque<>();
   private final List<List<ReplayFrame>> savedClips = new ArrayList<>();
   private final TimerUtil keyTimer = new TimerUtil();
   private class_1309 trackedTarget = null;
   private long postKillUntil = 0L;
   private List<ReplayFrame> activeClip = null;

   public static final class ReplayFrame {
      public final long time;
      public final double x, y, z;
      public final float yaw, pitch;

      public ReplayFrame(long time, double x, double y, double z, float yaw, float pitch) {
         this.time = time;
         this.x = x;
         this.y = y;
         this.z = z;
         this.yaw = yaw;
         this.pitch = pitch;
      }
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      if (mc.field_1724 == null) {
         return;
      }

      if (this.openMenuBtn.getValue()) {
         this.openMenuBtn.setValue(false);
         this.openReplayMenu();
      } else if (this.openMenuKey.isPressed() && this.keyTimer.finished(300L)) {
         this.keyTimer.reset();
         this.openReplayMenu();
      }

      long now = System.currentTimeMillis();
      ReplayFrame frame = new ReplayFrame(
         now,
         mc.field_1724.method_23317(),
         mc.field_1724.method_23318(),
         mc.field_1724.method_23321(),
         mc.field_1724.method_36454(),
         mc.field_1724.method_36455()
      );

      this.ringBuffer.addLast(frame);
      long maxAge = (long)(this.preKillSeconds.getValue() * 1000.0F);
      while (!this.ringBuffer.isEmpty() && now - this.ringBuffer.peekFirst().time > maxAge) {
         this.ringBuffer.removeFirst();
      }

      if (AttackAura.target != null) {
         this.trackedTarget = AttackAura.target;
      }

      if (this.trackedTarget != null && !this.trackedTarget.method_5805() && this.activeClip == null) {
         this.activeClip = new ArrayList<>(this.ringBuffer);
         this.postKillUntil = now + (long)(this.postKillSeconds.getValue() * 1000.0F);
         this.trackedTarget = null;
         ChatUtils.addChatMessage("§d[Replay] §fУбийство! Запись продолжается ещё " + this.postKillSeconds.getValue().intValue() + "с...");
      }

      if (this.activeClip != null) {
         this.activeClip.add(frame);
         if (now >= this.postKillUntil) {
            this.savedClips.add(this.activeClip);
            ChatUtils.addChatMessage("§d[Replay] §aКлип #" + this.savedClips.size() + " сохранён (" + this.activeClip.size() + " кадров).");
            this.activeClip = null;
         }
      }
   }

   private void openReplayMenu() {
      ChatUtils.addChatMessage("§d[Replay] §fСохранённых клипов: §e" + this.savedClips.size());
   }
}
