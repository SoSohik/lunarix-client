package ru.mentions.module.impl.misc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import org.lwjgl.glfw.GLFW;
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

@ModuleInfo(
   name = "Replay",
   desc = "Записывает последние 30-60с до убийства и 10с после, сохраняет в папку replays",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class Replay extends Module {
   public final SliderSetting preKillSeconds = new SliderSetting(this, "До убийства (сек)", 45.0F, 30.0F, 60.0F, 5.0F);
   public final SliderSetting postKillSeconds = new SliderSetting(this, "После убийства (сек)", 10.0F, 5.0F, 20.0F, 1.0F);
   public final BooleanSetting openMenuBtn = new BooleanSetting(this, "Открыть меню реплеев", false);
   public final BindSetting openMenuKey = new BindSetting(this, "Бинд меню реплеев", -1);

   private final Deque<ReplayFrame> ringBuffer = new ArrayDeque<>();
   private final List<String> savedFiles = new ArrayList<>();
   private long keyTimer = 0L;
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
      if (mc.field_1724 == null || mc.field_1687 == null) {
         return;
      }

      long now = System.currentTimeMillis();
      int key = this.openMenuKey.getValue();
      boolean keyDown = key > 0 && GLFW.glfwGetKey(mc.method_22683().method_4490(), key) == 1;

      if (this.openMenuBtn.getValue()) {
         this.openMenuBtn.set(false);
         this.openReplayMenu();
      } else if (keyDown && now - this.keyTimer >= 350L) {
         this.keyTimer = now;
         this.openReplayMenu();
      }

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

      if (AttackAura.target instanceof class_1657 p) {
         this.trackedTarget = p;
      } else {
         for (class_1297 ent : mc.field_1687.method_18112()) {
            if (ent instanceof class_1657 p && p != mc.field_1724
               && ru.mentions.Client.get().friendManager().isFriend(p.method_5477().getString())
               && (!p.method_5805() || p.method_6032() <= 0.0F)) {
               this.trackedTarget = p;
               break;
            }
         }
      }

      if (this.trackedTarget != null && (!this.trackedTarget.method_5805() || this.trackedTarget.method_6032() <= 0.0F) && this.activeClip == null) {
         this.activeClip = new ArrayList<>(this.ringBuffer);
         this.postKillUntil = now + (long)(this.postKillSeconds.getValue() * 1000.0F);
         this.trackedTarget = null;
         ChatUtils.addChatMessage("§d[Replay] §fУбийство! Запись продолжается ещё " + this.postKillSeconds.getValue().intValue() + "с...");
      }

      if (this.activeClip != null) {
         this.activeClip.add(frame);
         if (now >= this.postKillUntil) {
            List<ReplayFrame> clipToSave = this.activeClip;
            this.activeClip = null;
            this.saveClipToDisk(clipToSave);
         }
      }
   }

   private void saveClipToDisk(List<ReplayFrame> clip) {
      String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
      Path dir = Paths.get("replays");
      Path file = dir.resolve("clip_" + stamp + ".txt");
      try {
         Files.createDirectories(dir);
         StringBuilder sb = new StringBuilder();
         for (ReplayFrame f : clip) {
            sb.append(f.time).append(',').append(f.x).append(',').append(f.y).append(',').append(f.z).append(',').append(f.yaw).append(',').append(f.pitch).append('\n');
         }
         Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
         this.savedFiles.add(file.getFileName().toString());
         ChatUtils.addChatMessage("§d[Replay] §aКлип сохранён: §e" + file.getFileName() + " §7(" + clip.size() + " кадров)");
      } catch (IOException ex) {
         ChatUtils.addChatMessage("§c[Replay] Ошибка сохранения: " + ex.getMessage());
      }
   }

   private void openReplayMenu() {
      mc.method_1507(new ru.mentions.screen.ReplayScreen(this.savedFiles));
   }
}
