package ru.mentions.module.impl.misc;

import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BooleanSetting;

@ModuleInfo(
   name = "DiscordRPC",
   desc = "Отображает статус игры, сервер и здоровье в Discord Rich Presence",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class DiscordRPC extends Module {
   private static final String DEFAULT_APP_ID = "1210946482166956052";
   public final BooleanSetting showServer = new BooleanSetting(this, "Показывать сервер", true);
   public final BooleanSetting showHealth = new BooleanSetting(this, "Показывать здоровье", true);

   private long updateTimer = 0L;
   private long startTime = 0L;
   private RandomAccessFile pipe = null;
   private boolean connected = false;

   @Override
   public void onEnable() {
      this.startTime = System.currentTimeMillis() / 1000L;
      this.connectAsync();
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.closePipe();
      super.onDisable();
   }

   private void connectAsync() {
      new Thread(() -> {
         this.closePipe();
         for (int i = 0; i < 10; i++) {
            try {
               this.pipe = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
               String handshake = "{\"v\":1,\"client_id\":\"" + DEFAULT_APP_ID + "\"}";
               this.sendFrame(0, handshake);
               this.connected = true;
               return;
            } catch (Exception ignored) {
            }
         }
      }, "Lunarix-DiscordRPC").start();
   }

   @EventHandler
   public void onUpdate(EventUpdate e) {
      long now = System.currentTimeMillis();
      if (now - this.updateTimer < 5000L) {
         return;
      }
      this.updateTimer = now;

      if (!this.connected) {
         this.connectAsync();
         return;
      }

      String details = "В меню";
      if (mc.field_1724 != null) {
         if (this.showServer.getValue() && mc.method_1558() != null) {
            details = "Сервер: " + mc.method_1558().field_3761;
         } else {
            details = "В игре";
         }
         if (this.showHealth.getValue()) {
            details += String.format(" | HP: %.0f", mc.field_1724.method_6032());
         }
      }

      String finalDetails = details.replace("\"", "'");
      new Thread(() -> {
         try {
            long pid = ProcessHandle.current().pid();
            String json = "{\"cmd\":\"SET_ACTIVITY\",\"args\":{\"pid\":" + pid
               + ",\"activity\":{\"details\":\"" + finalDetails
               + "\",\"state\":\"Lunarix Client 1.21.11\",\"timestamps\":{\"start\":" + this.startTime
               + "}}},\"nonce\":\"" + System.nanoTime() + "\"}";
            this.sendFrame(1, json);
         } catch (Exception ex) {
            this.connected = false;
            this.closePipe();
         }
      }, "Lunarix-DiscordRPC-Send").start();
   }

   private synchronized void sendFrame(int opcode, String json) throws Exception {
      if (this.pipe == null) {
         return;
      }
      byte[] data = json.getBytes(StandardCharsets.UTF_8);
      ByteBuffer buf = ByteBuffer.allocate(8 + data.length).order(ByteOrder.LITTLE_ENDIAN);
      buf.putInt(opcode);
      buf.putInt(data.length);
      buf.put(data);
      this.pipe.write(buf.array());
   }

   private synchronized void closePipe() {
      this.connected = false;
      if (this.pipe != null) {
         try {
            this.pipe.close();
         } catch (Exception ignored) {
         }
         this.pipe = null;
      }
   }
}
