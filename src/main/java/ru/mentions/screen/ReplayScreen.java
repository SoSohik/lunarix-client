package ru.mentions.screen;

import java.awt.Color;
import java.io.File;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_4185;
import net.minecraft.class_437;

@Environment(EnvType.CLIENT)
public class ReplayScreen extends class_437 {
   private final List<String> clips;

   public ReplayScreen(List<String> clips) {
      super(class_2561.method_43470("Lunarix Replays"));
      this.clips = clips;
   }

   @Override
   protected void method_25426() {
      int cx = this.field_22789 / 2;
      this.method_37063(
         class_4185.method_46430(class_2561.method_43470("Закрыть"), btn -> this.method_25419())
            .method_46434(cx - 60, this.field_22790 - 36, 120, 20)
            .method_46431()
      );
   }

   @Override
   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      context.method_25294(0, 0, this.field_22789, this.field_22790, new Color(10, 10, 16, 200).getRGB());
      int cx = this.field_22789 / 2;
      context.method_27534(this.field_22793, class_2561.method_43470("§dLunarix Replays §7(" + this.clips.size() + ")"), cx, 24, -1);

      File dir = new File("replays");
      File[] files = dir.exists() ? dir.listFiles((d, name) -> name.endsWith(".mp4") || name.endsWith(".txt")) : null;
      int y = 55;
      if (files == null || files.length == 0) {
         context.method_27534(this.field_22793, class_2561.method_43470("§7Пока нет сохранённых MP4 реплеев. Убейте игрока, чтобы записать клип!"), cx, y + 20, -1);
      } else {
         for (int i = Math.max(0, files.length - 10); i < files.length; i++) {
            File f = files[i];
            context.method_25294(cx - 140, y, cx + 140, y + 18, new Color(24, 24, 34, 210).getRGB());
            context.method_51433(this.field_22793, "§f" + f.getName() + " §7(" + (f.length() / 1024L) + " KB)", cx - 132, y + 5, -1, true);
            y += 22;
         }
      }

      super.method_25394(context, mouseX, mouseY, delta);
   }
}
