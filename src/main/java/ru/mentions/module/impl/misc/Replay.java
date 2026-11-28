package ru.mentions.module.impl.misc;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_1297;
import net.minecraft.class_1309;
import net.minecraft.class_1657;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import ru.mentions.manager.event_impl.EventDisplay;
import ru.mentions.manager.event_impl.EventUpdate;
import ru.mentions.manager.events.orbit.EventHandler;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.BindSetting;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.module.impl.combat.AttackAura;
import ru.mentions.utils.math.ChatUtils;

@ModuleInfo(
   name = "Replay",
   desc = "Записывает клипы убийств в MP4 (настраиваемые FPS и качество) в папку replays",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class Replay extends Module {
   public final SliderSetting preKillSeconds = new SliderSetting(this, "До убийства (сек)", 45.0F, 30.0F, 60.0F, 5.0F);
   public final SliderSetting postKillSeconds = new SliderSetting(this, "После убийства (сек)", 10.0F, 5.0F, 20.0F, 1.0F);
   public final SliderSetting fps = new SliderSetting(this, "FPS видео", 30.0F, 15.0F, 60.0F, 5.0F);
   public final ModeSetting quality = new ModeSetting(this, "Качество", "Среднее", "Низкое", "Среднее", "Высокое", "Ультра");
   public final BooleanSetting openMenuBtn = new BooleanSetting(this, "Открыть меню реплеев", false);
   public final BindSetting openMenuKey = new BindSetting(this, "Бинд меню реплеев", -1);

   private final Deque<VideoFrame> ringBuffer = new ArrayDeque<>();
   private final List<String> savedFiles = new ArrayList<>();
   private final ExecutorService capturePool = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Lunarix-Replay-Capture");
      t.setDaemon(true);
      return t;
   });
   private final AtomicInteger pendingJobs = new AtomicInteger(0);
   private ByteBuffer pixelBuf;
   private long lastCaptureMs = 0L;
   private long keyTimer = 0L;
   private class_1309 trackedTarget = null;
   private long postKillUntil = 0L;
   private List<VideoFrame> activeClip = null;
   private int clipTargetFps = 30;
   private String clipQuality = "Среднее";

   public static final class VideoFrame {
      public final long time;
      public final int width;
      public final int height;
      public final byte[] jpeg;

      public VideoFrame(long time, int width, int height, byte[] jpeg) {
         this.time = time;
         this.width = width;
         this.height = height;
         this.jpeg = jpeg;
      }
   }

   @Override
   public void onDisable() {
      synchronized (this.ringBuffer) {
         this.ringBuffer.clear();
      }
      this.activeClip = null;
      this.trackedTarget = null;
   }

   @EventHandler
   public void onDisplay(EventDisplay e) {
      if (mc.field_1724 == null || mc.field_1687 == null || mc.field_1755 != null) {
         return;
      }
      long now = System.currentTimeMillis();
      int targetFps = Math.max(10, this.fps.getValue().intValue());
      long interval = 1000L / (long)targetFps;
      if (now - this.lastCaptureMs < interval || this.pendingJobs.get() >= 3) {
         return;
      }

      int fbW = mc.method_22683().method_4489();
      int fbH = mc.method_22683().method_4506();
      if (fbW <= 0 || fbH <= 0) {
         return;
      }
      this.lastCaptureMs = now;

      int needed = fbW * fbH * 3;
      if (this.pixelBuf == null || this.pixelBuf.capacity() < needed) {
         this.pixelBuf = ByteBuffer.allocateDirect(needed).order(ByteOrder.nativeOrder());
      }
      this.pixelBuf.clear();
      GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
      GL11.glReadPixels(0, 0, fbW, fbH, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, this.pixelBuf);

      byte[] rawRgb = new byte[needed];
      this.pixelBuf.rewind();
      this.pixelBuf.get(rawRgb);

      float scale = this.qualityScale();
      float jpegQ = this.qualityJpeg();
      long maxAge = (long)(this.preKillSeconds.getValue() * 1000.0F);

      this.pendingJobs.incrementAndGet();
      this.capturePool.submit(() -> {
         try {
            VideoFrame vf = encodeJpegFrame(now, rawRgb, fbW, fbH, scale, jpegQ);
            synchronized (this.ringBuffer) {
               this.ringBuffer.addLast(vf);
               while (!this.ringBuffer.isEmpty() && now - this.ringBuffer.peekFirst().time > maxAge) {
                  this.ringBuffer.removeFirst();
               }
               if (this.activeClip != null) {
                  this.activeClip.add(vf);
               }
            }
         } catch (Exception ignored) {
         } finally {
            this.pendingJobs.decrementAndGet();
         }
      });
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
         synchronized (this.ringBuffer) {
            this.activeClip = new ArrayList<>(this.ringBuffer);
         }
         this.clipTargetFps = Math.max(10, this.fps.getValue().intValue());
         this.clipQuality = this.quality.getValue();
         this.postKillUntil = now + (long)(this.postKillSeconds.getValue() * 1000.0F);
         this.trackedTarget = null;
         ChatUtils.addChatMessage("§d[Replay] §fУбийство! Запись MP4 продолжается ещё " + this.postKillSeconds.getValue().intValue() + "с...");
      }

      if (this.activeClip != null && now >= this.postKillUntil) {
         List<VideoFrame> clipToSave;
         synchronized (this.ringBuffer) {
            clipToSave = this.activeClip;
            this.activeClip = null;
         }
         int saveFps = this.clipTargetFps;
         String saveQual = this.clipQuality;
         new Thread(() -> this.saveClipToMp4(clipToSave, saveFps, saveQual), "Lunarix-Replay-Export").start();
      }
   }

   private float qualityScale() {
      if (this.quality.is("Низкое")) return 0.5F;
      if (this.quality.is("Среднее")) return 0.75F;
      return 1.0F;
   }

   private float qualityJpeg() {
      if (this.quality.is("Низкое")) return 0.55F;
      if (this.quality.is("Среднее")) return 0.75F;
      if (this.quality.is("Высокое")) return 0.88F;
      return 0.95F;
   }

   private static int qualityCrf(String q) {
      if ("Низкое".equals(q)) return 28;
      if ("Среднее".equals(q)) return 23;
      if ("Высокое".equals(q)) return 18;
      return 14;
   }

   private static VideoFrame encodeJpegFrame(long time, byte[] rgb, int srcW, int srcH, float scale, float jpegQ) throws IOException {
      int dstW = Math.max(2, ((int)(srcW * scale)) & ~1);
      int dstH = Math.max(2, ((int)(srcH * scale)) & ~1);

      BufferedImage srcImg = new BufferedImage(srcW, srcH, BufferedImage.TYPE_INT_RGB);
      int[] pixels = new int[srcW * srcH];
      for (int y = 0; y < srcH; y++) {
         int srcRow = (srcH - 1 - y) * srcW * 3;
         int dstRow = y * srcW;
         for (int x = 0; x < srcW; x++) {
            int idx = srcRow + x * 3;
            int r = rgb[idx] & 0xFF;
            int g = rgb[idx + 1] & 0xFF;
            int b = rgb[idx + 2] & 0xFF;
            pixels[dstRow + x] = (r << 16) | (g << 8) | b;
         }
      }
      srcImg.setRGB(0, 0, srcW, srcH, pixels, 0, srcW);

      BufferedImage outImg = srcImg;
      if (dstW != srcW || dstH != srcH) {
         outImg = new BufferedImage(dstW, dstH, BufferedImage.TYPE_INT_RGB);
         Graphics2D g2 = outImg.createGraphics();
         g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
         g2.drawImage(srcImg, 0, 0, dstW, dstH, null);
         g2.dispose();
      }

      ByteArrayOutputStream baos = new ByteArrayOutputStream(65536);
      Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
      ImageWriter writer = writers.next();
      try (MemoryCacheImageOutputStream mcios = new MemoryCacheImageOutputStream(baos)) {
         writer.setOutput(mcios);
         ImageWriteParam param = writer.getDefaultWriteParam();
         param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
         param.setCompressionQuality(jpegQ);
         writer.write(null, new IIOImage(outImg, null, null), param);
      } finally {
         writer.dispose();
      }
      return new VideoFrame(time, dstW, dstH, baos.toByteArray());
   }

   private void saveClipToMp4(List<VideoFrame> clip, int targetFps, String qual) {
      if (clip == null || clip.isEmpty()) {
         ChatUtils.addChatMessage("§c[Replay] Нет кадров для сохранения MP4!");
         return;
      }
      String stamp = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());
      Path dir = Paths.get("replays");
      Path outFile = dir.resolve("clip_" + stamp + ".mp4");
      try {
         Files.createDirectories(dir);
         String ffmpeg = findFfmpeg();
         if (ffmpeg != null && encodeWithFfmpeg(ffmpeg, clip, outFile, targetFps, qualityCrf(qual))) {
            this.savedFiles.add(outFile.getFileName().toString());
            ChatUtils.addChatMessage("§d[Replay] §aMP4 сохранён (H.264): §e" + outFile.getFileName() + " §7(" + clip.size() + " кадров, " + targetFps + " FPS)");
            return;
         }
         writeMjpegMp4(clip, outFile, targetFps);
         this.savedFiles.add(outFile.getFileName().toString());
         ChatUtils.addChatMessage("§d[Replay] §aMP4 сохранён: §e" + outFile.getFileName() + " §7(" + clip.size() + " кадров, " + targetFps + " FPS)");
      } catch (Exception ex) {
         ChatUtils.addChatMessage("§c[Replay] Ошибка сохранения MP4: " + ex.getMessage());
      }
   }

   private static String findFfmpeg() {
      String[] candidates = {"ffmpeg", "replays/ffmpeg.exe", "C:\\ffmpeg\\bin\\ffmpeg.exe"};
      for (String c : candidates) {
         try {
            Process p = new ProcessBuilder(c, "-version").redirectErrorStream(true).start();
            if (p.waitFor() == 0) {
               return c;
            }
         } catch (Exception ignored) {
         }
      }
      return null;
   }

   private static boolean encodeWithFfmpeg(String ffmpeg, List<VideoFrame> clip, Path outFile, int fps, int crf) {
      Path tmpDir = null;
      try {
         tmpDir = Files.createTempDirectory("lunarix_replay_");
         for (int i = 0; i < clip.size(); i++) {
            Files.write(tmpDir.resolve(String.format("f_%05d.jpg", i)), clip.get(i).jpeg);
         }
         ProcessBuilder pb = new ProcessBuilder(
            ffmpeg, "-y",
            "-framerate", String.valueOf(fps),
            "-i", tmpDir.resolve("f_%05d.jpg").toAbsolutePath().toString(),
            "-c:v", "libx264",
            "-preset", "fast",
            "-crf", String.valueOf(crf),
            "-pix_fmt", "yuv420p",
            "-movflags", "+faststart",
            outFile.toAbsolutePath().toString()
         );
         pb.redirectErrorStream(true);
         Process proc = pb.start();
         proc.getInputStream().readAllBytes();
         return proc.waitFor() == 0 && Files.exists(outFile);
      } catch (Exception ignored) {
         return false;
      } finally {
         if (tmpDir != null) {
            try {
               File[] list = tmpDir.toFile().listFiles();
               if (list != null) {
                  for (File f : list) f.delete();
               }
               Files.deleteIfExists(tmpDir);
            } catch (Exception ignored) {
            }
         }
      }
   }

   // Pure-Java ISO BMFF (MP4) muxer with MJPEG frames (objectTypeIndication 0x6C)
   private static void writeMjpegMp4(List<VideoFrame> clip, Path outFile, int fps) throws IOException {
      int w = clip.get(0).width;
      int h = clip.get(0).height;
      int timescale = Math.max(1, fps) * 1000;
      int sampleDur = 1000;
      int count = clip.size();
      long totalDur = (long)count * (long)sampleDur;

      byte[] ftyp = box("ftyp", concat(
         ascii("isom"), int32(512), ascii("isom"), ascii("iso2"), ascii("mp41")
      ));

      long mdatPayloadSize = 0L;
      for (VideoFrame vf : clip) {
         mdatPayloadSize += vf.jpeg.length;
      }
      int mdatHeaderSize = 8;
      int firstChunkOffset = ftyp.length + mdatHeaderSize;

      byte[] esds = fullBox("esds", 0, 0, new byte[]{
         0x03, 0x19, 0x00, 0x01, 0x00,
         0x04, 0x11, 0x6C, 0x11, 0x00, 0x00, 0x00, 0x00, 0x0F, 0x42, 0x40, 0x00, 0x0F, 0x42, 0x40,
         0x06, 0x01, 0x02
      });

      ByteArrayOutputStream mp4vBody = new ByteArrayOutputStream();
      DataOutputStream mp4vOut = new DataOutputStream(mp4vBody);
      mp4vOut.write(new byte[6]);
      mp4vOut.writeShort(1); // data_reference_index
      mp4vOut.write(new byte[16]);
      mp4vOut.writeShort(w);
      mp4vOut.writeShort(h);
      mp4vOut.writeInt(0x00480000); // 72 dpi
      mp4vOut.writeInt(0x00480000);
      mp4vOut.writeInt(0);
      mp4vOut.writeShort(1); // frame_count
      mp4vOut.write(new byte[32]); // compressorname
      mp4vOut.writeShort(0x0018); // depth = 24
      mp4vOut.writeShort(-1);
      mp4vOut.write(esds);
      byte[] mp4v = box("mp4v", mp4vBody.toByteArray());

      byte[] stsd = fullBox("stsd", 0, 0, concat(int32(1), mp4v));
      byte[] stts = fullBox("stts", 0, 0, concat(int32(1), int32(count), int32(sampleDur)));
      byte[] stsc = fullBox("stsc", 0, 0, concat(int32(1), int32(1), int32(count), int32(1)));

      ByteArrayOutputStream stszBody = new ByteArrayOutputStream();
      DataOutputStream stszOut = new DataOutputStream(stszBody);
      stszOut.writeInt(0); // sample_size = 0 (variable)
      stszOut.writeInt(count);
      for (VideoFrame vf : clip) {
         stszOut.writeInt(vf.jpeg.length);
      }
      byte[] stsz = fullBox("stsz", 0, 0, stszBody.toByteArray());
      byte[] stco = fullBox("stco", 0, 0, concat(int32(1), int32(firstChunkOffset)));
      byte[] stbl = box("stbl", concat(stsd, stts, stsc, stsz, stco));

      byte[] dref = fullBox("dref", 0, 0, concat(int32(1), fullBox("url ", 0, 1, new byte[0])));
      byte[] dinf = box("dinf", dref);
      byte[] vmhd = fullBox("vmhd", 0, 1, new byte[8]);
      byte[] minf = box("minf", concat(vmhd, dinf, stbl));

      byte[] mdhd = fullBox("mdhd", 0, 0, concat(
         int32(0), int32(0), int32(timescale), int32((int)totalDur), new byte[]{0x55, (byte)0xC4, 0x00, 0x00}
      ));
      byte[] hdlr = fullBox("hdlr", 0, 0, concat(
         int32(0), ascii("vide"), int32(0), int32(0), int32(0), ascii("VideoHandler\0")
      ));
      byte[] mdia = box("mdia", concat(mdhd, hdlr, minf));

      byte[] tkhd = fullBox("tkhd", 0, 3, concat(
         int32(0), int32(0), int32(1), int32(0), int32((int)totalDur),
         new byte[8], int16(0), int16(0), int16(0), int16(0),
         identityMatrix(), int32(w << 16), int32(h << 16)
      ));
      byte[] trak = box("trak", concat(tkhd, mdia));

      byte[] mvhd = fullBox("mvhd", 0, 0, concat(
         int32(0), int32(0), int32(timescale), int32((int)totalDur),
         int32(0x00010000), int16(0x0100), new byte[10],
         identityMatrix(), new byte[24], int32(2)
      ));
      byte[] moov = box("moov", concat(mvhd, trak));

      try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(outFile))) {
         out.write(ftyp);
         out.writeInt((int)(mdatHeaderSize + mdatPayloadSize));
         out.write(ascii("mdat"));
         for (VideoFrame vf : clip) {
            out.write(vf.jpeg);
         }
         out.write(moov);
      }
   }

   private static byte[] box(String type, byte[] body) throws IOException {
      ByteArrayOutputStream b = new ByteArrayOutputStream(8 + body.length);
      DataOutputStream d = new DataOutputStream(b);
      d.writeInt(8 + body.length);
      d.write(ascii(type));
      d.write(body);
      return b.toByteArray();
   }

   private static byte[] fullBox(String type, int version, int flags, byte[] body) throws IOException {
      ByteArrayOutputStream b = new ByteArrayOutputStream(12 + body.length);
      DataOutputStream d = new DataOutputStream(b);
      d.writeInt(12 + body.length);
      d.write(ascii(type));
      d.writeInt((version << 24) | (flags & 0xFFFFFF));
      d.write(body);
      return b.toByteArray();
   }

   private static byte[] ascii(String s) {
      return s.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
   }

   private static byte[] int32(int v) {
      return new byte[]{(byte)(v >> 24), (byte)(v >> 16), (byte)(v >> 8), (byte)v};
   }

   private static byte[] int16(int v) {
      return new byte[]{(byte)(v >> 8), (byte)v};
   }

   private static byte[] identityMatrix() throws IOException {
      return concat(
         int32(0x00010000), int32(0), int32(0),
         int32(0), int32(0x00010000), int32(0),
         int32(0), int32(0), int32(0x40000000)
      );
   }

   private static byte[] concat(byte[]... parts) throws IOException {
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      for (byte[] p : parts) b.write(p);
      return b.toByteArray();
   }

   private void openReplayMenu() {
      mc.method_1507(new ru.mentions.screen.ReplayScreen(this.savedFiles));
   }
}
