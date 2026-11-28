package ru.mentions.screen;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.Color;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_1799;
import net.minecraft.class_310;
import net.minecraft.class_3283;
import net.minecraft.class_3288;
import net.minecraft.class_640;
import ru.mentions.Client;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.settings.Setting;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.MultiBooleanSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.module.api.settings.impl.StringSetting;
import ru.mentions.manager.Theme;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.math.MathUtil;
import ru.mentions.utils.render.font.Font;
import ru.mentions.utils.render.RenderUtil;

@Environment(EnvType.CLIENT)
public final class AiAgentPanel {
   private static final String GEMINI_API_KEY = "AQ.Ab8RN6J5iO1yiK_b9xH4FEP9cROA6KECsXgTBsJYuo1PvwbQQw";
   private static final String GROQ_API_KEY = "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";
   private static final long STATUS_REFRESH_MS = 5L * 60L * 1000L;

   enum Provider { GROQ, GEMINI }
   enum ModelStatus { CHECKING, AVAILABLE, UNAVAILABLE }

   static final class ModelOption {
      final String id;
      final String label;
      final Provider provider;
      volatile ModelStatus status = ModelStatus.CHECKING;

      ModelOption(String id, String label, Provider provider) {
         this.id = id;
         this.label = label;
         this.provider = provider;
      }
   }

   private static final ModelOption[] MODELS = {
      new ModelOption("qwen/qwen3.8-27b", "Qwen 3.8 27B", Provider.GROQ),
      new ModelOption("openai/gpt-oss-120b", "GPT-OSS 120B", Provider.GROQ),
      new ModelOption("llama-3.3-70b-versatile", "Llama 3.3 70B", Provider.GROQ),
      new ModelOption("gemini-2.5-flash", "Gemini 2.5 Flash", Provider.GEMINI),
      new ModelOption("gemini-2.5-flash-lite", "Gemini 2.5 Lite", Provider.GEMINI),
      new ModelOption("gemini-2.0-flash", "Gemini 2.0 Flash", Provider.GEMINI)
   };
   private static volatile int selectedModelIdx = 0; // default: qwen/qwen3.8-27b (Groq)
   private static volatile long lastStatusCheckMs = 0L;
   private static volatile boolean statusChecking = false;

   private static final Gson GSON = new Gson();
   private static final HttpClient HTTP = HttpClient.newBuilder()
      .version(HttpClient.Version.HTTP_2)
      .connectTimeout(Duration.ofSeconds(5))
      .build();

   private final List<ChatMsg> history = new ArrayList<>();
   public boolean open = false;
   private boolean typing = false;
   private boolean thinking = false;
   private boolean modelMenuOpen = false;
   private String input = "";
   private static int usedTokens = -1;

   private float wx = -1.0F;
   private float wy = -1.0F;
   private float extraW = 25.0F;
   private float extraH = 20.0F;
   private boolean dragging = false;
   private float dragOffX = 0.0F;
   private float dragOffY = 0.0F;
   private boolean resizing = false;
   private float resizeStartX = 0.0F;
   private float resizeStartY = 0.0F;
   private float resizeBaseW = 0.0F;
   private float resizeBaseH = 0.0F;
   private int scrollLines = 0;

   private static long fpsSum = 0L;
   private static long fpsSamples = 0L;
   private static long lastFpsSampleMs = 0L;

   static final class ChatMsg {
      final boolean isAi;
      String text;

      ChatMsg(boolean isAi, String text) {
         this.isAi = isAi;
         this.text = text;
      }
   }

   public AiAgentPanel() {
      loadDailyTokens();
      this.history.add(new ChatMsg(true, "Привет! Я Lunarix AI. Спрашивай про софт или настройку!"));
   }

   public void toggle(float menuX, float menuY, float menuW, float S, int screenWidth) {
      this.open = !this.open;
      if (this.open && (this.wx < 0.0F || this.wy < 0.0F)) {
         float pw = this.panelW(S);
         float rightX = menuX + menuW + 8.0F * S;
         this.wx = rightX + pw <= screenWidth - 6.0F * S ? rightX : Math.max(6.0F * S, menuX - pw - 8.0F * S);
         this.wy = menuY;
      }
      if (this.open) {
         refreshModelStatusesIfNeeded();
      }
      if (!this.open) {
         this.typing = false;
         this.dragging = false;
         this.modelMenuOpen = false;
      }
   }

   private static Path getTokenFile() {
      String player = class_310.method_1551().method_1548() != null ? class_310.method_1551().method_1548().method_1676() : "player";
      String date = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
      return Paths.get("config", "ai_tokens_" + player + "_" + date + ".txt");
   }

   static synchronized int getUsedTokens() {
      if (usedTokens < 0) {
         loadDailyTokens();
      }
      return usedTokens;
   }

   static synchronized void loadDailyTokens() {
      try {
         Path f = getTokenFile();
         if (Files.exists(f)) {
            usedTokens = Math.max(0, Integer.parseInt(Files.readString(f, StandardCharsets.UTF_8).trim()));
         } else {
            usedTokens = 0;
         }
      } catch (Exception ignored) {
         usedTokens = 0;
      }
   }

   static synchronized void addTokens(int delta) {
      if (usedTokens < 0) {
         loadDailyTokens();
      }
      if (delta <= 0) {
         return;
      }
      usedTokens = usedTokens + delta;
      try {
         Path f = getTokenFile();
         Files.createDirectories(f.getParent());
         Files.writeString(f, String.valueOf(usedTokens), StandardCharsets.UTF_8);
      } catch (Exception ignored) {
      }
   }

   private void drawMascot(float x, float y, float s, float alpha, int accent) {
      int body = ColorUtil.replAlpha(ColorUtil.multDark(ColorUtil.background(), 0.55F), alpha);
      int glowCol = ColorUtil.replAlpha(accent, alpha);
      // Antenna + cute rounded head + glowing eyes + smile
      RenderUtil.Render2D.rect(x + s * 0.44F, y - s * 0.22F, s * 0.12F, s * 0.24F, glowCol, s * 0.06F);
      RenderUtil.Render2D.rect(x + s * 0.36F, y - s * 0.32F, s * 0.28F, s * 0.16F, glowCol, s * 0.08F);
      RenderUtil.Render2D.rect(x, y, s, s, body, s * 0.32F);
      RenderUtil.Render2D.outline(x, y, s, s, Math.max(0.6F, s * 0.08F), glowCol, s * 0.32F);
      RenderUtil.Render2D.rect(x + s * 0.22F, y + s * 0.32F, s * 0.18F, s * 0.24F, glowCol, s * 0.08F);
      RenderUtil.Render2D.rect(x + s * 0.60F, y + s * 0.32F, s * 0.18F, s * 0.24F, glowCol, s * 0.08F);
      RenderUtil.Render2D.rect(x + s * 0.34F, y + s * 0.70F, s * 0.32F, s * 0.10F, ColorUtil.replAlpha(-1, alpha * 0.85F), s * 0.05F);
   }

   private float panelW(float S) {
      return (195.0F + this.extraW) * S;
   }

   private float panelH(float S) {
      return (235.0F + this.extraH) * S;
   }

   private static void sampleFps() {
      long now = System.currentTimeMillis();
      if (now - lastFpsSampleMs >= 250L) {
         lastFpsSampleMs = now;
         int fps = class_310.method_1551().method_47599();
         if (fps > 0) {
            fpsSum += fps;
            fpsSamples++;
            if (fpsSamples > 400L) {
               fpsSum /= 2L;
               fpsSamples /= 2L;
            }
         }
      }
   }

   public void render(float S, float globalAnim, float mouseX, float mouseY, Font draw, Font regular) {
      sampleFps();
      if (!this.open || globalAnim <= 0.02F) {
         return;
      }
      refreshModelStatusesIfNeeded();

      float w = this.panelW(S);
      float h = this.panelH(S);
      float textScale = 1.0F + Math.min(0.45F, (this.extraW / 195.0F) * 0.32F);
      float fontSize = 5.3F * S * textScale;
      float lineStep = 10.5F * S * textScale;
      int accent = ColorUtil.client();
      int bg = ColorUtil.multDark(ColorUtil.background(), 0.82F);

      RenderUtil.Render2D.glow(this.wx, this.wy, w, h, ColorUtil.replAlpha(accent, globalAnim * 0.14F), 10.0F * S, 10.0F * S, 1.0F);
      RenderUtil.Blur.blur(this.wx, this.wy, w, h, globalAnim * 0.82F, 10.0F * S, ColorUtil.replAlpha(bg, globalAnim));
      RenderUtil.Render2D.outline(this.wx, this.wy, w, h, 0.7F * S, ColorUtil.replAlpha(accent, globalAnim * 0.42F), 10.0F * S);

      // Header + Mascot + Model Selector Pill + Close X
      this.drawMascot(this.wx + 9.0F * S, this.wy + 9.0F * S, 13.0F * S, globalAnim, accent);
      draw.draw("Lunarix AI", this.wx + 27.0F * S, this.wy + 8.5F * S, 7.5F * S, ColorUtil.replAlpha(-1, globalAnim));
      regular.draw("Маскот", this.wx + 27.0F * S, this.wy + 16.5F * S, 5.2F * S, ColorUtil.replAlpha(accent, globalAnim * 0.9F));

      ModelOption curModel = MODELS[Math.max(0, Math.min(selectedModelIdx, MODELS.length - 1))];
      String pillTxt = curModel.label + " v";
      float pillW = regular.getWidth(pillTxt, 5.0F * S) + 12.0F * S;
      float pillH = 12.5F * S;
      float pillX = this.wx + w - 20.0F * S - pillW;
      float pillY = this.wy + 8.5F * S;
      boolean pillHov = MathUtil.isHovered(mouseX, mouseY, pillX, pillY, pillW, pillH);
      RenderUtil.Render2D.rect(pillX, pillY, pillW, pillH, ColorUtil.replAlpha(accent, globalAnim * (this.modelMenuOpen || pillHov ? 0.30F : 0.16F)), 4.0F * S);
      RenderUtil.Render2D.outline(pillX, pillY, pillW, pillH, 0.5F * S, ColorUtil.replAlpha(accent, globalAnim * 0.65F), 4.0F * S);
      int dotCol = curModel.status == ModelStatus.AVAILABLE ? new Color(75, 235, 115).getRGB()
         : (curModel.status == ModelStatus.UNAVAILABLE ? new Color(255, 75, 75).getRGB() : new Color(255, 200, 60).getRGB());
      RenderUtil.Render2D.rect(pillX + 3.5F * S, pillY + 4.3F * S, 3.8F * S, 3.8F * S, ColorUtil.replAlpha(dotCol, globalAnim), 2.0F * S);
      regular.draw(pillTxt, pillX + 9.0F * S, pillY + 3.3F * S, 5.0F * S, ColorUtil.replAlpha(-1, globalAnim * 0.95F));

      draw.draw("X", this.wx + w - 15.0F * S, this.wy + 10.0F * S, 7.0F * S, ColorUtil.replAlpha(-1, globalAnim * 0.75F));

      // Unlimited status
      float barX = this.wx + 9.0F * S;
      float barY = this.wy + 27.0F * S;
      float barW = w - 18.0F * S;
      int tokensNow = getUsedTokens();
      RenderUtil.Render2D.rect(barX, barY, barW, 3.0F * S, ColorUtil.replAlpha(accent, globalAnim * 0.45F), 1.5F * S);
      regular.draw("Токены: " + tokensNow + " (безлимит)", barX, barY + 5.5F * S, 5.2F * S, ColorUtil.replAlpha(-1, globalAnim * 0.65F));

      // Chat Area
      float chatY = this.wy + 43.0F * S;
      float chatH = h - 72.0F * S;
      RenderUtil.Render2D.rect(this.wx + 7.0F * S, chatY, w - 14.0F * S, chatH, ColorUtil.replAlpha(0xFF000000, globalAnim * 0.25F), 6.0F * S);

      float lineY = chatY + 5.0F * S;
      float maxW = w - 34.0F * S;
      List<String> lines = new ArrayList<>();
      List<Boolean> lineIsAi = new ArrayList<>();
      List<Boolean> lineFirst = new ArrayList<>();
      for (ChatMsg m : this.history) {
         String prefix = m.isAi ? "" : "Вы: ";
         List<String> wrapped = wrapText(prefix + m.text, maxW, s -> (double)regular.getWidth(s, fontSize));
         for (int j = 0; j < wrapped.size(); j++) {
            lines.add(wrapped.get(j));
            lineIsAi.add(m.isAi);
            lineFirst.add(j == 0);
         }
      }
      int maxLines = Math.max(1, (int)((chatH - 12.0F * S) / lineStep));
      int maxScroll = Math.max(0, lines.size() - maxLines);
      if (this.scrollLines > maxScroll) this.scrollLines = maxScroll;
      if (this.scrollLines < 0) this.scrollLines = 0;
      int end = lines.size() - this.scrollLines;
      int start = Math.max(0, end - maxLines);
      for (int i = start; i < end; i++) {
         boolean ai = lineIsAi.get(i);
         if (ai && lineFirst.get(i)) {
            this.drawMascot(this.wx + 11.0F * S, lineY + 0.5F * S, 7.5F * S * textScale, globalAnim, accent);
         }
         int col = ai ? (lines.get(i).startsWith("[>]") ? ColorUtil.replAlpha(accent, globalAnim * 0.95F) : ColorUtil.replAlpha(-1, globalAnim * 0.92F))
                      : ColorUtil.replAlpha(accent, globalAnim * 0.95F);
         regular.draw(lines.get(i), this.wx + (ai ? (11.0F + 10.0F * textScale) : 11.0F) * S, lineY + 1.0F * S, fontSize, col);
         lineY += lineStep;
      }

      if (this.thinking) {
         this.drawMascot(this.wx + 11.0F * S, chatY + chatH - 12.0F * S, 7.5F * S, globalAnim, accent);
         regular.draw("Генерирую...", this.wx + 21.0F * S, chatY + chatH - 11.5F * S, 5.2F * S, ColorUtil.replAlpha(accent, globalAnim));
      }

      // Input Box + Send Button
      float inX = this.wx + 7.0F * S;
      float inY = this.wy + h - 24.0F * S;
      float inW = w - 45.0F * S;
      float inH = 17.0F * S;
      RenderUtil.Render2D.rect(inX, inY, inW, inH, ColorUtil.replAlpha(0xFF000000, globalAnim * 0.35F), 5.0F * S);
      RenderUtil.Render2D.outline(inX, inY, inW, inH, 0.5F * S, ColorUtil.replAlpha(accent, globalAnim * (this.typing ? 0.85F : 0.25F)), 5.0F * S);
      String shown = this.input.isEmpty() && !this.typing ? "Спросить AI..." : this.input + (this.typing ? "_" : "");
      while (!shown.isEmpty() && regular.getWidth(shown, 5.5F * S * textScale) > inW - 10.0F * S) {
         shown = shown.substring(1);
      }
      regular.draw(shown, inX + 5.0F * S, inY + 5.0F * S, 5.5F * S * Math.min(1.2F, textScale), ColorUtil.replAlpha(-1, globalAnim * (this.input.isEmpty() && !this.typing ? 0.45F : 0.95F)));

      float btnX = inX + inW + 4.0F * S;
      float btnW = 24.0F * S;
      boolean btnHov = MathUtil.isHovered(mouseX, mouseY, btnX, inY, btnW, inH);
      RenderUtil.Render2D.rect(btnX, inY, btnW, inH, ColorUtil.replAlpha(accent, globalAnim * (btnHov ? 0.85F : 0.65F)), 5.0F * S);
      draw.drawCentered("OK", btnX + btnW * 0.5F, inY + 4.5F * S, 5.8F * S, ColorUtil.replAlpha(-1, globalAnim));

      // Resize grip (bottom-right)
      RenderUtil.Render2D.rect(this.wx + w - 8.5F * S, this.wy + h - 4.5F * S, 5.0F * S, 1.2F * S, ColorUtil.replAlpha(accent, globalAnim * 0.55F), 0.5F * S);
      RenderUtil.Render2D.rect(this.wx + w - 4.5F * S, this.wy + h - 8.5F * S, 1.2F * S, 5.0F * S, ColorUtil.replAlpha(accent, globalAnim * 0.55F), 0.5F * S);

      // Model Selector Dropdown
      if (this.modelMenuOpen) {
         float dropW = Math.min(w - 16.0F * S, 175.0F * S);
         float rowH = 15.5F * S;
         float dropH = MODELS.length * rowH + 8.0F * S;
         float dropX = this.wx + w - dropW - 8.0F * S;
         float dropY = this.wy + 24.0F * S;
         RenderUtil.Render2D.rect(dropX, dropY, dropW, dropH, ColorUtil.replAlpha(ColorUtil.multDark(bg, 0.95F), globalAnim * 0.96F), 6.0F * S);
         RenderUtil.Render2D.outline(dropX, dropY, dropW, dropH, 0.6F * S, ColorUtil.replAlpha(accent, globalAnim * 0.75F), 6.0F * S);
         for (int i = 0; i < MODELS.length; i++) {
            ModelOption opt = MODELS[i];
            float ry = dropY + 4.0F * S + i * rowH;
            boolean sel = i == selectedModelIdx;
            boolean hov = MathUtil.isHovered(mouseX, mouseY, dropX + 3.0F * S, ry, dropW - 6.0F * S, rowH - 1.5F * S);
            if (sel || hov) {
               RenderUtil.Render2D.rect(dropX + 3.0F * S, ry, dropW - 6.0F * S, rowH - 1.5F * S, ColorUtil.replAlpha(accent, globalAnim * (sel ? 0.28F : 0.14F)), 4.0F * S);
            }
            regular.draw(opt.label, dropX + 7.0F * S, ry + 4.2F * S, 5.1F * S, ColorUtil.replAlpha(-1, globalAnim * 0.95F));
            String stText = opt.status == ModelStatus.AVAILABLE ? "Доступна"
               : (opt.status == ModelStatus.UNAVAILABLE ? "Недоступна" : "Проверка...");
            int stCol = opt.status == ModelStatus.AVAILABLE ? new Color(75, 235, 115).getRGB()
               : (opt.status == ModelStatus.UNAVAILABLE ? new Color(255, 75, 75).getRGB() : new Color(255, 200, 60).getRGB());
            float stW = regular.getWidth(stText, 4.7F * S);
            regular.draw(stText, dropX + dropW - stW - 7.0F * S, ry + 4.4F * S, 4.7F * S, ColorUtil.replAlpha(stCol, globalAnim));
         }
      }
   }

   public boolean mouseClicked(float mouseX, float mouseY, int button, float S) {
      if (!this.open || button != 0) {
         return false;
      }
      float w = this.panelW(S);
      float h = this.panelH(S);
      if (!MathUtil.isHovered(mouseX, mouseY, this.wx, this.wy, w, h)) {
         this.typing = false;
         this.modelMenuOpen = false;
         return false;
      }

      if (this.modelMenuOpen) {
         float dropW = Math.min(w - 16.0F * S, 175.0F * S);
         float rowH = 15.5F * S;
         float dropH = MODELS.length * rowH + 8.0F * S;
         float dropX = this.wx + w - dropW - 8.0F * S;
         float dropY = this.wy + 24.0F * S;
         if (MathUtil.isHovered(mouseX, mouseY, dropX, dropY, dropW, dropH)) {
            for (int i = 0; i < MODELS.length; i++) {
               float ry = dropY + 4.0F * S + i * rowH;
               if (MathUtil.isHovered(mouseX, mouseY, dropX + 3.0F * S, ry, dropW - 6.0F * S, rowH - 1.5F * S)) {
                  selectedModelIdx = i;
                  this.modelMenuOpen = false;
                  return true;
               }
            }
            return true;
         }
         this.modelMenuOpen = false;
      }

      if (MathUtil.isHovered(mouseX, mouseY, this.wx + w - 16.0F * S, this.wy + h - 16.0F * S, 16.0F * S, 16.0F * S)) {
         this.resizing = true;
         this.resizeStartX = mouseX;
         this.resizeStartY = mouseY;
         this.resizeBaseW = this.extraW;
         this.resizeBaseH = this.extraH;
         return true;
      }

      if (MathUtil.isHovered(mouseX, mouseY, this.wx + w - 20.0F * S, this.wy + 4.0F * S, 16.0F * S, 16.0F * S)) {
         this.open = false;
         this.typing = false;
         this.modelMenuOpen = false;
         return true;
      }

      if (MathUtil.isHovered(mouseX, mouseY, this.wx + w - 110.0F * S, this.wy + 6.0F * S, 88.0F * S, 17.0F * S)) {
         this.modelMenuOpen = !this.modelMenuOpen;
         if (this.modelMenuOpen) {
            refreshModelStatusesIfNeeded();
         }
         return true;
      }

      if (MathUtil.isHovered(mouseX, mouseY, this.wx, this.wy, w, 26.0F * S)) {
         this.dragging = true;
         this.dragOffX = mouseX - this.wx;
         this.dragOffY = mouseY - this.wy;
         return true;
      }

      float inX = this.wx + 7.0F * S;
      float inY = this.wy + h - 24.0F * S;
      float inW = w - 45.0F * S;
      float inH = 17.0F * S;
      float btnX = inX + inW + 4.0F * S;
      if (MathUtil.isHovered(mouseX, mouseY, inX, inY, inW, inH)) {
         this.typing = true;
         return true;
      }
      if (MathUtil.isHovered(mouseX, mouseY, btnX, inY, 24.0F * S, inH)) {
         this.sendPrompt();
         return true;
      }

      this.typing = false;
      return true;
   }

   public boolean mouseDragged(float mouseX, float mouseY, float S, int screenWidth, int screenHeight) {
      if (!this.open) {
         return false;
      }
      if (this.resizing) {
         float dx = (mouseX - this.resizeStartX) / Math.max(0.25F, S);
         float dy = (mouseY - this.resizeStartY) / Math.max(0.25F, S);
         this.extraW = Math.max(0.0F, Math.min(280.0F, this.resizeBaseW + dx));
         this.extraH = Math.max(0.0F, Math.min(200.0F, this.resizeBaseH + dy));
         return true;
      }
      if (!this.dragging) {
         return false;
      }
      float w = this.panelW(S);
      float h = this.panelH(S);
      this.wx = Math.max(4.0F, Math.min(screenWidth - w - 4.0F, mouseX - this.dragOffX));
      this.wy = Math.max(4.0F, Math.min(screenHeight - h - 4.0F, mouseY - this.dragOffY));
      return true;
   }

   public boolean mouseReleased() {
      boolean acted = false;
      if (this.dragging) {
         this.dragging = false;
         acted = true;
      }
      if (this.resizing) {
         this.resizing = false;
         acted = true;
      }
      return acted;
   }

   public boolean mouseScrolled(float mouseX, float mouseY, double amount, float S) {
      if (!this.open) {
         return false;
      }
      float w = this.panelW(S);
      float h = this.panelH(S);
      if (!MathUtil.isHovered(mouseX, mouseY, this.wx, this.wy, w, h)) {
         return false;
      }
      this.scrollLines += amount > 0 ? 2 : -2;
      if (this.scrollLines < 0) this.scrollLines = 0;
      return true;
   }

   public boolean keyPressed(class_11908 keyInput) {
      if (!this.open || !this.typing) {
         return false;
      }
      int key = keyInput.comp_4795();
      if (key == 256) {
         this.typing = false;
         return true;
      }
      if (key == 257 || key == 335) {
         this.sendPrompt();
         return true;
      }
      if (key == 259 && !this.input.isEmpty()) {
         this.input = this.input.substring(0, this.input.length() - 1);
         return true;
      }
      return true;
   }

   public boolean charTyped(class_11905 charInput) {
      if (!this.open || !this.typing) {
         return false;
      }
      if (charInput.method_74227() && this.input.length() < 160) {
         this.input += charInput.method_74226();
      }
      return true;
   }

   private void sendPrompt() {
      if (this.thinking) {
         return;
      }
      String q = this.input.trim();
      if (q.isEmpty()) {
         return;
      }

      this.input = "";
      this.scrollLines = 0;
      this.history.add(new ChatMsg(false, q));
      ChatMsg aiMsg = new ChatMsg(true, "...");
      this.history.add(aiMsg);
      this.thinking = true;

      String contextPrompt = buildClientContext(this.history, q);
      new Thread(() -> streamGemini(
         contextPrompt,
         chunkText -> class_310.method_1551().execute(() -> aiMsg.text = chunkText),
         actionLog -> class_310.method_1551().execute(() -> {
            int idx = this.history.indexOf(aiMsg);
            ChatMsg logMsg = new ChatMsg(true, "[>] " + actionLog);
            if (idx >= 0) this.history.add(idx, logMsg);
            else this.history.add(logMsg);
         }),
         AiAgentPanel::addTokens,
         err -> class_310.method_1551().execute(() -> aiMsg.text = err),
         () -> class_310.method_1551().execute(() -> this.thinking = false)
      ), "Lunarix-AI-Panel").start();
   }

   static List<String> wrapText(String text, float maxW, ToDoubleFunction<String> measurer) {
      List<String> out = new ArrayList<>();
      if (text == null || text.isEmpty()) {
         out.add("");
         return out;
      }
      for (String para : text.split("\n")) {
         StringBuilder cur = new StringBuilder();
         for (String word : para.split(" ")) {
            String candidate = cur.isEmpty() ? word : cur + " " + word;
            if (measurer.applyAsDouble(candidate) <= maxW) {
               cur.setLength(0);
               cur.append(candidate);
            } else {
               if (!cur.isEmpty()) {
                  out.add(cur.toString());
                  cur.setLength(0);
               }
               if (measurer.applyAsDouble(word) <= maxW) {
                  cur.append(word);
               } else {
                  for (int i = 0; i < word.length(); i++) {
                     char c = word.charAt(i);
                     if (measurer.applyAsDouble(cur.toString() + c) > maxW && !cur.isEmpty()) {
                        out.add(cur.toString());
                        cur.setLength(0);
                     }
                     cur.append(c);
                  }
               }
            }
         }
         if (!cur.isEmpty() || out.isEmpty()) {
            out.add(cur.toString());
         }
      }
      return out;
   }

   static String buildClientContext(List<ChatMsg> history, String userQuestion) {
      sampleFps();
      class_310 mc = class_310.method_1551();
      String player = mc.method_1548() != null ? mc.method_1548().method_1676() : "Player";
      String server = mc.method_1558() != null ? mc.method_1558().field_3761 : (mc.method_1542() ? "Singleplayer" : "Главное меню");
      int curFps = mc.method_47599();
      int avgFps = fpsSamples > 0 ? (int)(fpsSum / fpsSamples) : curFps;
      int ping = -1;
      if (mc.method_1562() != null && mc.field_1724 != null) {
         class_640 entry = mc.method_1562().method_2871(mc.field_1724.method_5667());
         if (entry != null) {
            ping = entry.method_2959();
         }
      }
      String hp = mc.field_1724 != null ? String.format(Locale.ROOT, "%.1f/%.1f", mc.field_1724.method_6032(), mc.field_1724.method_6063()) : "N/A";
      String pos = mc.field_1724 != null ? String.format(Locale.ROOT, "%.1f, %.1f, %.1f", mc.field_1724.method_23317(), mc.field_1724.method_23318(), mc.field_1724.method_23321()) : "N/A";
      String dim = mc.field_1687 != null ? mc.field_1687.method_27983().method_29177().toString() : "N/A";
      String held = "empty";
      if (mc.field_1724 != null) {
         class_1799 stack = mc.field_1724.method_6047();
         if (stack != null && !stack.method_7960()) {
            held = stack.method_7964().getString() + " x" + stack.method_7947();
         }
      }
      List<String> configs = Client.get().configManager().listConfigs();

      StringBuilder sb = new StringBuilder();
      sb.append("=== MINECRAFT ===\n");
      sb.append("Игрок: ").append(player).append(" | Сервер: ").append(server).append(" | Пинг: ").append(ping >= 0 ? ping + "ms" : "N/A").append("\n");
      sb.append("FPS: ").append(curFps).append(" | Средний FPS: ").append(avgFps).append(" | HP: ").append(hp).append("\n");
      sb.append("Координаты: ").append(pos).append(" | Мир: ").append(dim).append(" | В руке: ").append(held).append("\n");
      sb.append("Тема клиента: ").append(Client.get().guiManager().getCurrentTheme().name()).append(" | Конфиги: ").append(configs.isEmpty() ? "нет" : String.join(", ", configs)).append("\n");

      String qLower = userQuestion == null ? "" : userQuestion.toLowerCase(Locale.ROOT);
      String qTranslit = translitRuToLat(qLower);
      List<String> terms = new ArrayList<>();
      for (String t : (qLower + " " + qTranslit).split("[^\\p{L}\\p{N}]+")) {
         if (t.length() >= 3) terms.add(t);
      }
      boolean wantsRp = qLower.contains("рп") || qLower.contains("rp") || qLower.contains("пак") || qLower.contains("pack") || qLower.contains("ресурс");

      class_3283 rpMgr = mc.method_1520();
      if (rpMgr != null) {
         Set<String> enabledIds = new HashSet<>();
         for (class_3288 ep : rpMgr.method_14444()) {
            enabledIds.add(ep.method_14463());
         }
         List<String> activeRps = new ArrayList<>();
         List<String> availRps = new ArrayList<>();
         for (class_3288 prof : rpMgr.method_14441()) {
            String id = prof.method_14463();
            if ("vanilla".equals(id) || "fabric".equals(id)) continue;
            String label = prof.method_14457().getString();
            if (enabledIds.contains(id)) {
               activeRps.add(label);
            } else if (wantsRp && availRps.size() < 25) {
               availRps.add(label);
            }
         }
         sb.append("Активные РП: ").append(activeRps.isEmpty() ? "нет" : String.join(", ", activeRps)).append("\n");
         if (wantsRp && !availRps.isEmpty()) {
            sb.append("Доступные РП: ").append(String.join(", ", availRps)).append("\n");
         }
      }

      StringBuilder detailed = new StringBuilder();
      List<String> enabledMods = new ArrayList<>();
      List<String> allModNames = new ArrayList<>();
      int detailCount = 0;
      for (Module m : Client.get().moduleManager().values()) {
         String name = m.getName();
         allModNames.add(name);
         if (m.isEnabled()) {
            enabledMods.add(name);
         }

         String nLow = name.toLowerCase(Locale.ROOT);
         String dLow = m.getDesc() == null ? "" : m.getDesc().toLowerCase(Locale.ROOT);
         boolean matched = false;
         if (!terms.isEmpty()) {
            for (String term : terms) {
               if (nLow.contains(term) || dLow.contains(term)) {
                  matched = true;
                  break;
               }
            }
         }
         if (!matched) continue;

         List<Setting<?>> settings = m.getSettings();
         if (settings == null || settings.isEmpty() || detailCount >= 8) continue;
         detailed.append(name).append("[").append(m.isEnabled() ? "ON" : "OFF").append("](");
         boolean first = true;
         for (Setting<?> s : settings) {
            if (s instanceof BooleanSetting bs) {
               if (!first) detailed.append(", ");
               detailed.append(s.getName()).append("=").append(bs.getValue());
               first = false;
            } else if (s instanceof SliderSetting ss) {
               if (!first) detailed.append(", ");
               detailed.append(s.getName()).append("=").append(ss.displayValue()).append("[").append(ss.min).append("..").append(ss.max).append("]");
               first = false;
            } else if (s instanceof ModeSetting ms) {
               if (!first) detailed.append(", ");
               detailed.append(s.getName()).append("=").append(ms.getValue()).append("{").append(String.join("|", ms.values)).append("}");
               first = false;
            } else if (s instanceof ColorSetting cs) {
               if (!first) detailed.append(", ");
               detailed.append(s.getName()).append("=#").append(String.format("%06X", cs.getValue() & 0xFFFFFF));
               first = false;
            } else if (s instanceof StringSetting str) {
               if (!first) detailed.append(", ");
               detailed.append(s.getName()).append("=\"").append(str.getValue()).append("\"");
               first = false;
            } else if (s instanceof MultiBooleanSetting mb) {
               if (!first) detailed.append(", ");
               detailed.append(s.getName()).append("=[").append(mb.getNames()).append("]");
               first = false;
            }
         }
         detailed.append(")\n");
         detailCount++;
      }

      sb.append("Вкл модули: ").append(enabledMods.isEmpty() ? "нет" : String.join(", ", enabledMods)).append("\n");
      if (!terms.isEmpty()) {
         sb.append("Все модули: ").append(String.join(", ", allModNames)).append("\n");
      }
      if (detailed.length() > 0) {
         sb.append("Детали:\n").append(detailed);
      }

      if (history != null && history.size() > 2) {
         sb.append("Диалог:\n");
         int from = Math.max(0, history.size() - 5);
         for (int i = from; i < history.size() - 2; i++) {
            ChatMsg msg = history.get(i);
            if (!msg.text.startsWith("[>]") && !msg.text.startsWith("⚙")) {
               String txt = msg.text.length() > 100 ? msg.text.substring(0, 100) + "..." : msg.text;
               sb.append(msg.isAi ? "AI: " : "U: ").append(txt).append("\n");
            }
         }
      }

      sb.append("Q: ").append(userQuestion);
      if (sb.length() > 6000) {
         return sb.substring(0, 5800) + "\nQ: " + userQuestion;
      }
      return sb.toString();
   }

   private static String translitRuToLat(String s) {
      StringBuilder out = new StringBuilder(s.length());
      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         switch (c) {
            case 'а': out.append('a'); break;
            case 'б': out.append('b'); break;
            case 'в': out.append("v"); break;
            case 'г': case 'ґ': out.append('g'); break;
            case 'д': out.append('d'); break;
            case 'е': case 'є': case 'э': out.append('e'); break;
            case 'ж': out.append("zh"); break;
            case 'з': out.append('z'); break;
            case 'и': case 'і': case 'ї': case 'й': out.append('i'); break;
            case 'к': out.append('k'); break;
            case 'л': out.append('l'); break;
            case 'м': out.append('m'); break;
            case 'н': out.append('n'); break;
            case 'о': out.append('o'); break;
            case 'п': out.append('p'); break;
            case 'р': out.append('r'); break;
            case 'с': out.append('s'); break;
            case 'т': out.append('t'); break;
            case 'у': out.append('u'); break;
            case 'ф': out.append('f'); break;
            case 'х': out.append('h'); break;
            case 'ц': out.append("ts"); break;
            case 'ч': out.append("ch"); break;
            case 'ш': out.append("sh"); break;
            case 'щ': out.append("sch"); break;
            case 'ю': out.append("yu"); break;
            case 'я': out.append("ya"); break;
            case 'ь': case 'ъ': case 'ы': break;
            default: out.append(c);
         }
      }
      return out.toString();
   }

   private static final Pattern TAG_PATTERN = Pattern.compile("\\[(ENABLE|DISABLE|SET|CFG_LOAD|CFG_SAVE|RP_SET|RP_ENABLE|RP_DISABLE|THEME|CHAT):([^\\]]+)\\]");
   private static final String SYSTEM_PROMPT =
      "Ты — встроенный AI-ассистент Lunarix Client (Minecraft 1.21.11). Отвечай кратко, понятно и на языке пользователя (українська/русский/English). НЕ используй эмодзи (шрифт игры их не отображает).\n"
      + "Ты видишь все параметры игры (сервер, FPS, средний FPS, пинг, координаты, РП, тему) и ВСЕ точные настройки модулей. Никогда не выдумывай названия настроек — бери только точные имена из списка.\n"
      + "Для действий вставляй теги:\n"
      + "- [ENABLE:ИмяМодуля] | [DISABLE:ИмяМодуля]\n"
      + "- [SET:ИмяМодуля:ИмяНастройки=Значение] (цвета пиши как #RRGGBB, например [SET:WorldTweaks:Цвет тумана=#FF69B4])\n"
      + "- [RP_SET:ИмяРП] (включить только этот РП) | [RP_ENABLE:ИмяРП] | [RP_DISABLE:ИмяРП]\n"
      + "- [THEME:ИмяТемы] | [CFG_LOAD:ИмяКонфига] | [CFG_SAVE:ИмяКонфига] | [CHAT:команда_или_сообщение]";

   private static String buildPayload(String prompt, boolean disableThinking) {
      JsonObject root = new JsonObject();

      JsonObject sysInst = new JsonObject();
      JsonArray sysParts = new JsonArray();
      JsonObject sysPart = new JsonObject();
      sysPart.addProperty("text", SYSTEM_PROMPT);
      sysParts.add(sysPart);
      sysInst.add("parts", sysParts);
      root.add("systemInstruction", sysInst);

      JsonArray contents = new JsonArray();
      JsonObject userTurn = new JsonObject();
      userTurn.addProperty("role", "user");
      JsonArray userParts = new JsonArray();
      JsonObject userPart = new JsonObject();
      userPart.addProperty("text", prompt);
      userParts.add(userPart);
      userTurn.add("parts", userParts);
      contents.add(userTurn);
      root.add("contents", contents);

      JsonObject genCfg = new JsonObject();
      genCfg.addProperty("temperature", 0.4);
      genCfg.addProperty("maxOutputTokens", 512);
      if (disableThinking) {
         JsonObject thinkingCfg = new JsonObject();
         thinkingCfg.addProperty("thinkingBudget", 0);
         genCfg.add("thinkingConfig", thinkingCfg);
      }
      root.add("generationConfig", genCfg);
      return GSON.toJson(root);
   }

   static void refreshModelStatusesIfNeeded() {
      long now = System.currentTimeMillis();
      if (statusChecking || (lastStatusCheckMs > 0 && now - lastStatusCheckMs < STATUS_REFRESH_MS)) {
         return;
      }
      statusChecking = true;
      lastStatusCheckMs = now;
      new Thread(() -> {
         try {
            // Check Groq models list (0 tokens)
            Set<String> groqIds = new HashSet<>();
            boolean groqOk = false;
            try {
               HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.groq.com/openai/v1/models"))
                  .timeout(Duration.ofSeconds(6))
                  .header("Authorization", "Bearer " + GROQ_API_KEY)
                  .GET()
                  .build();
               HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
               if (resp.statusCode() == 200) {
                  groqOk = true;
                  JsonObject obj = JsonParser.parseString(resp.body()).getAsJsonObject();
                  if (obj.has("data") && obj.get("data").isJsonArray()) {
                     for (JsonElement el : obj.getAsJsonArray("data")) {
                        if (el.isJsonObject() && el.getAsJsonObject().has("id")) {
                           groqIds.add(el.getAsJsonObject().get("id").getAsString());
                        }
                     }
                  }
               }
            } catch (Exception ignored) {
            }

            for (ModelOption opt : MODELS) {
               if (opt.provider == Provider.GROQ) {
                  opt.status = (groqOk && (groqIds.isEmpty() || groqIds.contains(opt.id)))
                     ? ModelStatus.AVAILABLE : ModelStatus.UNAVAILABLE;
               } else {
                  try {
                     String url = "https://generativelanguage.googleapis.com/v1beta/models/" + opt.id + "?key=" + GEMINI_API_KEY;
                     HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(6))
                        .GET()
                        .build();
                     HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                     opt.status = resp.statusCode() == 200 ? ModelStatus.AVAILABLE : ModelStatus.UNAVAILABLE;
                  } catch (Exception ex) {
                     opt.status = ModelStatus.UNAVAILABLE;
                  }
               }
            }
         } finally {
            statusChecking = false;
         }
      }, "Lunarix-AI-Status").start();
   }

   private static String buildGroqPayload(String modelId, String prompt, boolean withReasoning) {
      JsonObject root = new JsonObject();
      root.addProperty("model", modelId);
      JsonArray messages = new JsonArray();

      JsonObject sysMsg = new JsonObject();
      sysMsg.addProperty("role", "system");
      sysMsg.addProperty("content", SYSTEM_PROMPT);
      messages.add(sysMsg);

      JsonObject userMsg = new JsonObject();
      userMsg.addProperty("role", "user");
      userMsg.addProperty("content", prompt);
      messages.add(userMsg);

      root.add("messages", messages);
      root.addProperty("temperature", 0.5);
      root.addProperty("max_completion_tokens", 512);
      root.addProperty("top_p", 1);
      root.addProperty("stream", true);
      if (withReasoning) {
         root.addProperty("reasoning_effort", "low");
      }
      return GSON.toJson(root);
   }

   static void streamGemini(
      String prompt,
      Consumer<String> onTextUpdate,
      Consumer<String> onActionLog,
      IntConsumer onTokens,
      Consumer<String> onError,
      Runnable onDone
   ) {
      try {
         int lastCode = 0;
         String lastErrDetail = null;
         boolean success = false;

         int startIdx = Math.max(0, Math.min(selectedModelIdx, MODELS.length - 1));
         for (int offset = 0; offset < MODELS.length; offset++) {
            int idx = (startIdx + offset) % MODELS.length;
            ModelOption opt = MODELS[idx];
            if (offset > 0 && opt.status == ModelStatus.UNAVAILABLE) {
               continue;
            }

            if (opt.provider == Provider.GROQ) {
               boolean retriedPlain = false;
               while (true) {
                  try {
                     String bodyStr = buildGroqPayload(opt.id, prompt, !retriedPlain);
                     HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.groq.com/openai/v1/chat/completions"))
                        .timeout(Duration.ofSeconds(18))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + GROQ_API_KEY)
                        .POST(HttpRequest.BodyPublishers.ofString(bodyStr, StandardCharsets.UTF_8))
                        .build();
                     HttpResponse<InputStream> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
                     lastCode = resp.statusCode();
                     if (lastCode != 200) {
                        String errBody = "";
                        try (InputStream errStream = resp.body()) {
                           errBody = new String(errStream.readAllBytes(), StandardCharsets.UTF_8);
                        }
                        lastErrDetail = extractApiError(errBody);
                        if (lastCode == 400 && !retriedPlain && errBody.contains("reasoning_effort")) {
                           retriedPlain = true;
                           continue;
                        }
                        if (lastCode != 413) {
                           opt.status = ModelStatus.UNAVAILABLE;
                        }
                        break;
                     }

                     StringBuilder rawAcc = new StringBuilder();
                     Set<String> executedTags = new HashSet<>();
                     int totalTokens = 0;
                     try (BufferedReader reader = new BufferedReader(new InputStreamReader(resp.body(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                           if (!line.startsWith("data:")) continue;
                           String json = line.substring(5).trim();
                           if (json.isEmpty() || json.equals("[DONE]")) continue;
                           JsonObject obj;
                           try {
                              obj = JsonParser.parseString(json).getAsJsonObject();
                           } catch (Exception parseEx) {
                              continue;
                           }
                           String chunk = extractGroqDelta(obj);
                           if (chunk != null && !chunk.isEmpty()) {
                              rawAcc.append(chunk);
                              processStreamChunk(rawAcc.toString(), executedTags, onTextUpdate, onActionLog);
                           }
                           int tok = extractGroqTokens(obj);
                           if (tok > 0) totalTokens = Math.max(totalTokens, tok);
                        }
                     }
                     if (totalTokens > 0) onTokens.accept(totalTokens);
                     String finalVisible = cleanVisibleText(rawAcc.toString());
                     onTextUpdate.accept(finalVisible.isEmpty() ? (executedTags.isEmpty() ? "Пустой ответ API" : "Готово!") : finalVisible);
                     opt.status = ModelStatus.AVAILABLE;
                     success = true;
                     break;
                  } catch (Exception ex) {
                     lastErrDetail = ex.getClass().getSimpleName() + (ex.getMessage() != null ? ": " + ex.getMessage() : "");
                     opt.status = ModelStatus.UNAVAILABLE;
                     break;
                  }
               }
            } else {
               String payloadWithThinkingOff = buildPayload(prompt, true);
               String payloadPlain = null;
               boolean retriedWithoutThinking = false;
               while (true) {
                  try {
                     String bodyStr = retriedWithoutThinking
                        ? (payloadPlain != null ? payloadPlain : (payloadPlain = buildPayload(prompt, false)))
                        : payloadWithThinkingOff;
                     String url = "https://generativelanguage.googleapis.com/v1beta/models/" + opt.id + ":streamGenerateContent?alt=sse&key=" + GEMINI_API_KEY;
                     HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(15))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(bodyStr, StandardCharsets.UTF_8))
                        .build();
                     HttpResponse<InputStream> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
                     lastCode = resp.statusCode();
                     if (lastCode != 200) {
                        String errBody = "";
                        try (InputStream errStream = resp.body()) {
                           errBody = new String(errStream.readAllBytes(), StandardCharsets.UTF_8);
                        }
                        lastErrDetail = extractApiError(errBody);
                        if (lastCode == 400 && !retriedWithoutThinking && errBody.contains("thinking")) {
                           retriedWithoutThinking = true;
                           continue;
                        }
                        if (lastCode != 413) {
                           opt.status = ModelStatus.UNAVAILABLE;
                        }
                        break;
                     }

                     StringBuilder rawAcc = new StringBuilder();
                     Set<String> executedTags = new HashSet<>();
                     int totalTokens = 0;
                     try (BufferedReader reader = new BufferedReader(new InputStreamReader(resp.body(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                           if (!line.startsWith("data:")) continue;
                           String json = line.substring(5).trim();
                           if (json.isEmpty() || json.equals("[DONE]")) continue;
                           JsonObject obj;
                           try {
                              obj = JsonParser.parseString(json).getAsJsonObject();
                           } catch (Exception parseEx) {
                              continue;
                           }
                           String chunk = extractTextFromResponse(obj);
                           if (chunk != null && !chunk.isEmpty()) {
                              rawAcc.append(chunk);
                              processStreamChunk(rawAcc.toString(), executedTags, onTextUpdate, onActionLog);
                           }
                           int tok = extractTotalTokens(obj);
                           if (tok > 0) totalTokens = Math.max(totalTokens, tok);
                        }
                     }
                     if (totalTokens > 0) onTokens.accept(totalTokens);
                     String finalVisible = cleanVisibleText(rawAcc.toString());
                     onTextUpdate.accept(finalVisible.isEmpty() ? (executedTags.isEmpty() ? "Пустой ответ API" : "Готово!") : finalVisible);
                     opt.status = ModelStatus.AVAILABLE;
                     success = true;
                     break;
                  } catch (Exception ex) {
                     lastErrDetail = ex.getClass().getSimpleName() + (ex.getMessage() != null ? ": " + ex.getMessage() : "");
                     opt.status = ModelStatus.UNAVAILABLE;
                     break;
                  }
               }
            }
            if (success) break;
         }

         if (!success) {
            String msg = lastCode > 0 ? ("Ошибка API (" + lastCode + ")" + (lastErrDetail != null ? ": " + lastErrDetail : "")) : ("Ошибка сети: " + (lastErrDetail != null ? lastErrDetail : "timeout"));
            onError.accept(msg);
         }
      } catch (Throwable ex) {
         onError.accept("Ошибка: " + ex.getMessage());
      } finally {
         onDone.run();
      }
   }

   private static void processStreamChunk(
      String currentRaw, Set<String> executedTags, Consumer<String> onTextUpdate, Consumer<String> onActionLog
   ) {
      Matcher m = TAG_PATTERN.matcher(currentRaw);
      while (m.find()) {
         String fullTag = m.group(0);
         if (executedTags.add(fullTag)) {
            String type = m.group(1);
            String arg = m.group(2).trim();
            class_310.method_1551().execute(() -> {
               String result = executeAction(type, arg);
               if (result != null) onActionLog.accept(result);
            });
         }
      }
      String visible = cleanVisibleText(currentRaw);
      if (!visible.isEmpty()) {
         onTextUpdate.accept(visible);
      }
   }

   private static String extractGroqDelta(JsonObject obj) {
      if (!obj.has("choices") || !obj.get("choices").isJsonArray()) return null;
      JsonArray choices = obj.getAsJsonArray("choices");
      if (choices.isEmpty()) return null;
      JsonObject c0 = choices.get(0).getAsJsonObject();
      if (!c0.has("delta") || !c0.get("delta").isJsonObject()) return null;
      JsonObject delta = c0.getAsJsonObject("delta");
      if (delta.has("content") && delta.get("content").isJsonPrimitive()) {
         return delta.get("content").getAsString();
      }
      return null;
   }

   private static int extractGroqTokens(JsonObject obj) {
      if (obj.has("usage") && obj.get("usage").isJsonObject()) {
         JsonObject u = obj.getAsJsonObject("usage");
         if (u.has("total_tokens") && u.get("total_tokens").isJsonPrimitive()) {
            return u.get("total_tokens").getAsInt();
         }
      }
      if (obj.has("x_groq") && obj.get("x_groq").isJsonObject()) {
         JsonObject xg = obj.getAsJsonObject("x_groq");
         if (xg.has("usage") && xg.get("usage").isJsonObject()) {
            JsonObject u = xg.getAsJsonObject("usage");
            if (u.has("total_tokens") && u.get("total_tokens").isJsonPrimitive()) {
               return u.get("total_tokens").getAsInt();
            }
         }
      }
      return 0;
   }

   private static String executeAction(String type, String arg) {
      try {
         switch (type) {
            case "ENABLE": {
               Module m = findModule(arg);
               if (m != null) {
                  m.setEnabled(true, true);
                  return "Вкл: " + m.getName();
               }
               return "Не найден модуль: " + arg;
            }
            case "DISABLE": {
               Module m = findModule(arg);
               if (m != null) {
                  m.setEnabled(false, true);
                  return "Выкл: " + m.getName();
               }
               return "Не найден модуль: " + arg;
            }
            case "CFG_LOAD": {
               boolean ok = Client.get().configManager().load(arg);
               return ok ? "Загружен конфиг: " + arg : "Конфиг не найден: " + arg;
            }
            case "CFG_SAVE": {
               Client.get().configManager().save(arg);
               return "Сохранён конфиг: " + arg;
            }
            case "RP_SET":
            case "RP_ENABLE":
            case "RP_DISABLE": {
               return handleResourcePack(type, arg);
            }
            case "THEME": {
               for (Theme t : Theme.values()) {
                  if (t.name().equalsIgnoreCase(arg.trim()) || t.getName().equalsIgnoreCase(arg.trim())) {
                     Menu.preSelectedTheme = Menu.selectedTheme;
                     Menu.selectedTheme = t;
                     Client.get().guiManager().setGuiTheme(t);
                     return "Тема: " + t.getName();
                  }
               }
               return "Не найдена тема: " + arg;
            }
            case "CHAT": {
               class_310 mc = class_310.method_1551();
               if (mc.field_1724 != null && mc.method_1562() != null) {
                  String msg = arg.trim();
                  if (msg.startsWith("/")) {
                     mc.method_1562().method_45730(msg.substring(1));
                  } else {
                     mc.method_1562().method_45729(msg);
                  }
                  return "Чат: " + msg;
               }
               return null;
            }
            case "SET": {
               int colon = arg.indexOf(':');
               int eq = arg.indexOf('=');
               if (colon <= 0 || eq <= colon) return null;
               String modName = arg.substring(0, colon).trim();
               String setName = arg.substring(colon + 1, eq).trim();
               String valStr = arg.substring(eq + 1).trim();
               Module m = findModule(modName);
               if (m == null) return "Не найден модуль: " + modName;
               Setting<?> s = findSetting(m, setName);
               if (s == null) return "Нет настройки " + modName + "." + setName;
               if (s instanceof BooleanSetting bs) {
                  boolean b = parseBool(valStr, !bs.getValue());
                  bs.set(b);
                  return m.getName() + "." + s.getName() + " = " + b;
               } else if (s instanceof SliderSetting ss) {
                  float f = Float.parseFloat(valStr.replace(',', '.'));
                  f = Math.max(ss.min, Math.min(ss.max, f));
                  ss.set(f);
                  return m.getName() + "." + s.getName() + " = " + ss.displayValue();
               } else if (s instanceof ModeSetting ms) {
                  for (String opt : ms.values) {
                     if (opt.equalsIgnoreCase(valStr) || ru.mentions.utils.RussianUi.text(opt).equalsIgnoreCase(valStr)) {
                        ms.set(opt);
                        return m.getName() + "." + s.getName() + " = " + opt;
                     }
                  }
                  return "Нет режима " + valStr + " в " + m.getName();
               } else if (s instanceof ColorSetting cs) {
                  Integer parsed = parseColor(valStr);
                  if (parsed != null) {
                     cs.set(parsed);
                     return m.getName() + "." + s.getName() + " = #" + String.format("%06X", parsed & 0xFFFFFF);
                  }
                  return "Неверный цвет: " + valStr;
               } else if (s instanceof StringSetting str) {
                  str.set(valStr);
                  return m.getName() + "." + s.getName() + " = " + valStr;
               } else if (s instanceof MultiBooleanSetting mb) {
                  String[] parts = valStr.split("[:=]", 2);
                  String optName = parts[0].trim();
                  BooleanSetting opt = mb.get(optName);
                  if (opt == null) {
                     for (BooleanSetting candidate : mb.getValues()) {
                        if (candidate.getName().equalsIgnoreCase(optName)
                           || (candidate.getDisplayName() != null && candidate.getDisplayName().equalsIgnoreCase(optName))) {
                           opt = candidate;
                           break;
                        }
                     }
                  }
                  if (opt != null) {
                     boolean b = parts.length > 1 ? parseBool(parts[1].trim(), !opt.getValue()) : !opt.getValue();
                     opt.set(b);
                     return m.getName() + "." + s.getName() + "[" + opt.getName() + "] = " + b;
                  }
               }
            }
         }
      } catch (Exception ex) {
         return "Ошибка действия: " + ex.getMessage();
      }
      return null;
   }

   private static String handleResourcePack(String type, String arg) {
      class_310 mc = class_310.method_1551();
      class_3283 mgr = mc.method_1520();
      if (mgr == null) return "Нет менеджера РП";
      mgr.method_14445();
      String q = arg.trim().toLowerCase(Locale.ROOT);
      class_3288 matched = null;
      for (class_3288 prof : mgr.method_14441()) {
         String id = prof.method_14463().toLowerCase(Locale.ROOT);
         String disp = prof.method_14457().getString().toLowerCase(Locale.ROOT);
         if (id.equals(q) || disp.equals(q) || id.contains(q) || disp.contains(q)) {
            if (!"vanilla".equals(id) && !"fabric".equals(id)) {
               matched = prof;
               break;
            }
         }
      }
      if (matched == null) return "РП не найден: " + arg;

      Set<String> enabled = new LinkedHashSet<>();
      for (class_3288 ep : mgr.method_14444()) {
         enabled.add(ep.method_14463());
      }
      if ("RP_SET".equals(type)) {
         enabled.clear();
         enabled.add("vanilla");
         enabled.add("fabric");
         enabled.add(matched.method_14463());
      } else if ("RP_ENABLE".equals(type)) {
         enabled.add(matched.method_14463());
      } else if ("RP_DISABLE".equals(type)) {
         enabled.remove(matched.method_14463());
      }
      mgr.method_14447(enabled);
      mc.field_1690.method_1640();
      mc.method_1521();
      return "РП " + ("RP_DISABLE".equals(type) ? "выкл: " : "вкл: ") + matched.method_14457().getString();
   }

   private static Integer parseColor(String s) {
      String v = s.trim().toLowerCase(Locale.ROOT);
      if (v.startsWith("#")) v = v.substring(1);
      else if (v.startsWith("0x")) v = v.substring(2);
      if (v.length() == 6 || v.length() == 8) {
         try {
            int val = (int)Long.parseLong(v, 16);
            return v.length() == 6 ? (0xFF000000 | val) : val;
         } catch (Exception ignored) {
         }
      }
      if (v.contains(",")) {
         String[] p = v.split(",");
         if (p.length >= 3) {
            try {
               int r = Math.max(0, Math.min(255, Integer.parseInt(p[0].trim())));
               int g = Math.max(0, Math.min(255, Integer.parseInt(p[1].trim())));
               int b = Math.max(0, Math.min(255, Integer.parseInt(p[2].trim())));
               int a = p.length >= 4 ? Math.max(0, Math.min(255, Integer.parseInt(p[3].trim()))) : 255;
               return new Color(r, g, b, a).getRGB();
            } catch (Exception ignored) {
            }
         }
      }
      if (v.contains("роз") || v.contains("pink")) return new Color(255, 105, 180).getRGB();
      if (v.contains("крас") || v.contains("черв") || v.contains("red")) return new Color(255, 60, 60).getRGB();
      if (v.contains("син") || v.contains("blue")) return new Color(65, 135, 255).getRGB();
      if (v.contains("голуб") || v.contains("блак") || v.contains("cyan") || v.contains("aqua")) return new Color(0, 225, 255).getRGB();
      if (v.contains("зел") || v.contains("green")) return new Color(75, 235, 115).getRGB();
      if (v.contains("фиол") || v.contains("фіол") || v.contains("purple")) return new Color(175, 85, 255).getRGB();
      if (v.contains("бел") || v.contains("біл") || v.contains("white")) return new Color(255, 255, 255).getRGB();
      if (v.contains("черн") || v.contains("чорн") || v.contains("black")) return new Color(20, 20, 25).getRGB();
      if (v.contains("желт") || v.contains("жовт") || v.contains("yellow")) return new Color(255, 225, 65).getRGB();
      if (v.contains("оранж") || v.contains("помаран") || v.contains("orange")) return new Color(255, 145, 45).getRGB();
      return null;
   }

   private static boolean parseBool(String v, boolean fallback) {
      if (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("on") || v.equals("1")
         || v.equalsIgnoreCase("да") || v.equalsIgnoreCase("так") || v.equalsIgnoreCase("вкл")) {
         return true;
      }
      if (v.equalsIgnoreCase("false") || v.equalsIgnoreCase("off") || v.equals("0")
         || v.equalsIgnoreCase("нет") || v.equalsIgnoreCase("ні") || v.equalsIgnoreCase("выкл")) {
         return false;
      }
      return fallback;
   }

   private static Module findModule(String name) {
      String norm = name.trim().replace(" ", "");
      for (Module m : Client.get().moduleManager().values()) {
         if (m.getName().equalsIgnoreCase(name.trim())
            || m.getBigName().equalsIgnoreCase(name.trim())
            || m.getName().equalsIgnoreCase(norm)) {
            return m;
         }
      }
      return null;
   }

   private static Setting<?> findSetting(Module m, String name) {
      String trimmed = name.trim();
      String norm = trimmed.replace(" ", "");
      for (Setting<?> s : m.getSettings()) {
         if (s.getName().equalsIgnoreCase(trimmed)
            || (s.getDisplayName() != null && s.getDisplayName().equalsIgnoreCase(trimmed))
            || s.getName().replace(" ", "").equalsIgnoreCase(norm)) {
            return s;
         }
      }
      return null;
   }

   private static String cleanVisibleText(String raw) {
      String noThink = raw.replaceAll("(?s)<think>.*?</think>", "");
      int openThink = noThink.indexOf("<think>");
      if (openThink >= 0) noThink = noThink.substring(0, openThink);
      return TAG_PATTERN.matcher(noThink).replaceAll("")
         .replaceAll("[ \\t]+", " ")
         .replaceAll("\\n{3,}", "\n\n")
         .trim();
   }

   private static String extractTextFromResponse(JsonObject obj) {
      if (!obj.has("candidates") || !obj.get("candidates").isJsonArray()) return null;
      JsonArray cands = obj.getAsJsonArray("candidates");
      if (cands.isEmpty()) return null;
      JsonObject c0 = cands.get(0).getAsJsonObject();
      if (!c0.has("content") || !c0.get("content").isJsonObject()) return null;
      JsonObject content = c0.getAsJsonObject("content");
      if (!content.has("parts") || !content.get("parts").isJsonArray()) return null;
      StringBuilder sb = new StringBuilder();
      for (JsonElement el : content.getAsJsonArray("parts")) {
         if (!el.isJsonObject()) continue;
         JsonObject part = el.getAsJsonObject();
         if (part.has("thought") && part.get("thought").isJsonPrimitive() && part.get("thought").getAsBoolean()) {
            continue;
         }
         if (part.has("text") && part.get("text").isJsonPrimitive()) {
            sb.append(part.get("text").getAsString());
         }
      }
      return sb.toString();
   }

   private static int extractTotalTokens(JsonObject obj) {
      if (!obj.has("usageMetadata") || !obj.get("usageMetadata").isJsonObject()) return 0;
      JsonObject u = obj.getAsJsonObject("usageMetadata");
      if (u.has("totalTokenCount") && u.get("totalTokenCount").isJsonPrimitive()) {
         return u.get("totalTokenCount").getAsInt();
      }
      int pt = u.has("promptTokenCount") ? u.get("promptTokenCount").getAsInt() : 0;
      int ct = u.has("candidatesTokenCount") ? u.get("candidatesTokenCount").getAsInt() : 0;
      int tt = u.has("thoughtsTokenCount") ? u.get("thoughtsTokenCount").getAsInt() : 0;
      return pt + ct + tt;
   }

   private static String extractApiError(String body) {
      try {
         JsonObject obj = JsonParser.parseString(body).getAsJsonObject();
         if (obj.has("error") && obj.get("error").isJsonObject()) {
            JsonObject err = obj.getAsJsonObject("error");
            if (err.has("message")) {
               String msg = err.get("message").getAsString();
               return msg.length() > 80 ? msg.substring(0, 80) + "..." : msg;
            }
         }
      } catch (Exception ignored) {
      }
      return null;
   }
}
