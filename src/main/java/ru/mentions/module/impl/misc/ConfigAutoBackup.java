package ru.mentions.module.impl.misc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.stream.Stream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.utils.math.ChatUtils;

@ModuleInfo(
   name = "ConfigAutoBackup",
   desc = "Автоматическое резервное копирование конфигов клиента",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class ConfigAutoBackup extends Module {
   public final SliderSetting intervalMinutes = new SliderSetting(this, "Интервал (мин)", 10.0F, 1.0F, 60.0F, 1.0F);
   private long timer = 0L;

   @Override
   public void onEnable() {
      this.timer = System.currentTimeMillis();
      super.onEnable();
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      long ms = (long)(this.intervalMinutes.getValue() * 60_000.0F);
      if ((System.currentTimeMillis() - this.timer >= ms)) {
         this.timer = System.currentTimeMillis();
         new Thread(this::performBackup, "Lunarix-Backup").start();
      }
   }

   public void performBackup() {
      String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
      Path src = Paths.get("config");
      Path dst = Paths.get("backups", "backup_" + stamp);
      if (!Files.exists(src)) {
         return;
      }
      try (Stream<Path> walk = Files.walk(src)) {
         walk.forEach(p -> {
            try {
               Path target = dst.resolve(src.relativize(p));
               if (Files.isDirectory(p)) {
                  Files.createDirectories(target);
               } else {
                  Files.createDirectories(target.getParent());
                  Files.copy(p, target, StandardCopyOption.REPLACE_EXISTING);
               }
            } catch (IOException ignored) {
            }
         });
         if (mc.field_1724 != null) {
            ChatUtils.addChatMessage("§a[Backup] §fКонфиги сохранены в §e" + dst);
         }
      } catch (IOException ignored) {
      }
   }
}
