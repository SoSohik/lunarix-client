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
import net.minecraft.class_3675;
import net.minecraft.class_3675.class_306;
import net.minecraft.class_3675.class_307;
import net.minecraft.class_640;
import org.joml.Vector2f;
import ru.mentions.Client;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.settings.Setting;
import ru.mentions.module.api.settings.impl.BindSetting;
import ru.mentions.module.api.settings.impl.BlockListSetting;
import ru.mentions.module.api.settings.impl.BooleanSetting;
import ru.mentions.module.api.settings.impl.BooleanSettingHud;
import ru.mentions.module.api.settings.impl.ButtonSetting;
import ru.mentions.module.api.settings.impl.ColorSetting;
import ru.mentions.module.api.settings.impl.DelimiterSetting;
import ru.mentions.module.api.settings.impl.DragSetting;
import ru.mentions.module.api.settings.impl.GroupSetting;
import ru.mentions.module.api.settings.impl.ListSetting;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.module.api.settings.impl.ModeSettingHud;
import ru.mentions.module.api.settings.impl.MultiBooleanSetting;
import ru.mentions.module.api.settings.impl.PixelGridSetting;
import ru.mentions.module.api.settings.impl.SliderSetting;
import ru.mentions.module.api.settings.impl.StringSetting;
import ru.mentions.manager.Theme;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.math.MathUtil;
import ru.mentions.utils.math.ServerUtil;
import ru.mentions.utils.render.font.Font;
import ru.mentions.utils.render.RenderUtil;

@Environment(EnvType.CLIENT)
public final class AiAgentPanel {
   private static final String GEMINI_API_KEY = "AQ.Ab8RN6J5iO1yiK_b9xH4FEP9cROA6KECsXgTBsJYuo1PvwbQQw";
   private static final String GROQ_API_KEY = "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";
   private static final String OPENROUTER_API_KEY = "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";
   private static final long STATUS_REFRESH_MS = 5L * 60L * 1000L;

   enum Provider { OPENROUTER, GROQ, GEMINI }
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
      new ModelOption("google/gemma-4-26b-a4b-it:free", "Gemma 4 26B (OR)", Provider.OPENROUTER),
      new ModelOption("google/gemma-4-31b-it:free", "Gemma 4 31B (OR)", Provider.OPENROUTER),
      new ModelOption("baidu/ernie-5.5-flash-preview:free", "ERNIE 5.5 Flash (OR)", Provider.OPENROUTER),
      new ModelOption("nvidia/nemotron-3-nano-omni-30b-a3b-reasoning:free", "Nemotron 30B (OR)", Provider.OPENROUTER),
      new ModelOption("liquid/lfm-3-1.7b:free", "LFM 3 1.7B (OR)", Provider.OPENROUTER),
      new ModelOption("particle-ai/particle-1:free", "Particle 1 (OR)", Provider.OPENROUTER),
      new ModelOption("qwen/qwen3.8-27b", "Qwen 3.8 27B", Provider.GROQ),
      new ModelOption("openai/gpt-oss-120b", "GPT-OSS 120B", Provider.GROQ),
      new ModelOption("llama-3.3-70b-versatile", "Llama 3.3 70B", Provider.GROQ),
      new ModelOption("gemini-2.5-flash", "Gemini 2.5 Flash", Provider.GEMINI),
      new ModelOption("gemini-2.5-flash-lite", "Gemini 2.5 Lite", Provider.GEMINI),
      new ModelOption("gemini-2.0-flash", "Gemini 2.0 Flash", Provider.GEMINI)
   };
   private static volatile int selectedModelIdx = 0; // default: Gemma 4 26B (OpenRouter)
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
         float dropW = Math.min(w - 16.0F * S, 185.0F * S);
         float rowH = 13.0F * S;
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
            regular.draw(opt.label, dropX + 7.0F * S, ry + 3.2F * S, 4.8F * S, ColorUtil.replAlpha(-1, globalAnim * 0.95F));
            String stText = opt.status == ModelStatus.AVAILABLE ? "Доступна"
               : (opt.status == ModelStatus.UNAVAILABLE ? "Недоступна" : "Проверка...");
            int stCol = opt.status == ModelStatus.AVAILABLE ? new Color(75, 235, 115).getRGB()
               : (opt.status == ModelStatus.UNAVAILABLE ? new Color(255, 75, 75).getRGB() : new Color(255, 200, 60).getRGB());
            float stW = regular.getWidth(stText, 4.5F * S);
            regular.draw(stText, dropX + dropW - stW - 7.0F * S, ry + 3.4F * S, 4.5F * S, ColorUtil.replAlpha(stCol, globalAnim));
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
         float dropW = Math.min(w - 16.0F * S, 185.0F * S);
         float rowH = 13.0F * S;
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
      String armor = mc.field_1724 != null ? String.valueOf(mc.field_1724.method_6096()) : "N/A";
      String food = mc.field_1724 != null ? String.valueOf(mc.field_1724.method_7344().method_7586()) : "N/A";
      String tps = String.format(Locale.ROOT, "%.1f", ServerUtil.TPS);
      String pos = mc.field_1724 != null ? String.format(Locale.ROOT, "%.1f, %.1f, %.1f", mc.field_1724.method_23317(), mc.field_1724.method_23318(), mc.field_1724.method_23321()) : "N/A";
      String dim = mc.field_1687 != null ? mc.field_1687.method_27983().method_29177().toString() : "N/A";
      String held = "empty";
      String offhand = "empty";
      if (mc.field_1724 != null) {
         class_1799 stack = mc.field_1724.method_6047();
         if (stack != null && !stack.method_7960()) {
            held = stack.method_7964().getString() + " x" + stack.method_7947();
         }
         class_1799 off = mc.field_1724.method_6079();
         if (off != null && !off.method_7960()) {
            offhand = off.method_7964().getString() + " x" + off.method_7947();
         }
      }
      List<String> configs = Client.get().configManager().listConfigs();

      StringBuilder sb = new StringBuilder();
      sb.append("=== MINECRAFT ===\n");
      sb.append("Игрок: ").append(player).append(" | Сервер: ").append(server).append(" | Пинг: ").append(ping >= 0 ? ping + "ms" : "N/A").append(" | TPS: ").append(tps).append("\n");
      sb.append("FPS: ").append(curFps).append(" | Средний FPS: ").append(avgFps).append(" | HP: ").append(hp).append(" | Броня: ").append(armor).append(" | Еда: ").append(food).append("\n");
      sb.append("Координаты: ").append(pos).append(" | Мир: ").append(dim).append(" | Рука: ").append(held).append(" | Левая: ").append(offhand).append("\n");
      sb.append("Тема клиента: ").append(Client.get().guiManager().getCurrentTheme().name()).append(" | Конфиги: ").append(configs.isEmpty() ? "нет" : String.join(", ", configs)).append("\n");

      StringBuilder termSrc = new StringBuilder();
      if (userQuestion != null) termSrc.append(userQuestion).append(' ');
      if (history != null) {
         int fromH = Math.max(0, history.size() - 4);
         for (int i = fromH; i < history.size(); i++) {
            ChatMsg hm = history.get(i);
            if (hm != null && hm.text != null && !hm.text.startsWith("[>]") && !hm.text.startsWith("⚙")) {
               termSrc.append(hm.text).append(' ');
            }
         }
      }
      String qLower = termSrc.toString().toLowerCase(Locale.ROOT);
      String qTranslit = translitRuToLat(qLower);
      List<String> terms = new ArrayList<>();
      List<String> rawWords = new ArrayList<>();
      for (String t : (qLower + " " + qTranslit).split("[^\\p{L}\\p{N}]+")) {
         if (t.length() >= 3 && !terms.contains(t)) terms.add(t);
         String pt = phoneticNorm(t);
         if (pt.length() >= 3 && !terms.contains(pt)) terms.add(pt);
         if (pt.length() >= 2) rawWords.add(pt);
      }
      for (int i = 0; i + 1 < rawWords.size(); i++) {
         String joined = rawWords.get(i) + rawWords.get(i + 1);
         if (joined.length() >= 4 && !terms.contains(joined)) terms.add(joined);
      }
      boolean wantsRp = qLower.contains("рп") || qLower.contains("rp") || qLower.contains("пак") || qLower.contains("pack") || qLower.contains("ресурс");
      boolean wantsTheme = qLower.contains("тем") || qLower.contains("theme") || qLower.contains("стил");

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
      List<String> boundMods = new ArrayList<>();
      List<String> allModNames = new ArrayList<>();
      int detailCount = 0;
      for (Module m : Client.get().moduleManager().values()) {
         String name = m.getName();
         allModNames.add(name);
         if (m.isEnabled()) {
            enabledMods.add(name);
         }
         if (m.getKey() > 0) {
            boundMods.add(name + "[" + keyDisplayName(m.getKey()) + "]");
         }

         String nLow = name.toLowerCase(Locale.ROOT);
         String bigLow = m.getBigName() == null ? "" : m.getBigName().toLowerCase(Locale.ROOT);
         String nNorm = phoneticNorm(nLow);
         String dLow = m.getDesc() == null ? "" : m.getDesc().toLowerCase(Locale.ROOT);
         boolean matched = false;
         if (!terms.isEmpty()) {
            for (String term : terms) {
               if (nLow.contains(term) || bigLow.contains(term) || nNorm.contains(term) || dLow.contains(term)
                  || (term.length() >= 4 && diceSimilarity(nNorm, term) >= 0.58F)) {
                  matched = true;
                  break;
               }
            }
            if (!matched && m.getSettings() != null) {
               for (Setting<?> s : m.getSettings()) {
                  String sn = s.getName() == null ? "" : s.getName().toLowerCase(Locale.ROOT);
                  for (String term : terms) {
                     if (sn.contains(term)) {
                        matched = true;
                        break;
                     }
                  }
                  if (matched) break;
               }
            }
         }
         if (!matched) continue;

         List<Setting<?>> settings = m.getSettings();
         if (settings == null || settings.isEmpty() || detailCount >= 12) continue;
         detailed.append(name).append("[").append(m.isEnabled() ? "ON" : "OFF").append("](");
         boolean first = true;
         for (Setting<?> s : settings) {
            if (!first) detailed.append(", ");
            detailed.append(describeSetting(s));
            first = false;
         }
         detailed.append(")\n");
         detailCount++;
      }

      sb.append("Вкл модули: ").append(enabledMods.isEmpty() ? "нет" : String.join(", ", enabledMods)).append("\n");
      sb.append("Бинды: ").append(boundMods.isEmpty() ? "нет" : String.join(", ", boundMods)).append("\n");
      if (wantsTheme) {
         List<String> themeNames = new ArrayList<>();
         for (Theme t : Theme.values()) {
            themeNames.add(t.getName());
         }
         sb.append("Доступные темы: ").append(String.join(", ", themeNames)).append("\n");
      }
      if (!terms.isEmpty()) {
         sb.append("Все модули: ").append(String.join(", ", allModNames)).append("\n");
      }
      if (detailed.length() > 0) {
         sb.append("Детали:\n").append(detailed);
      }

      List<String> scriptNames = ru.mentions.utils.script.ScriptManager.INSTANCE.listScripts();
      if (!scriptNames.isEmpty()) {
         sb.append("Scripts (Scripts tab): ").append(String.join(", ", scriptNames)).append("\n");
         for (String sn : scriptNames) {
            String serr = ru.mentions.utils.script.ScriptManager.INSTANCE.getLastError(sn);
            if (serr != null && !serr.isEmpty()) {
               sb.append("  !").append(sn).append(": ").append(serr).append("\n");
            }
         }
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

   private static String phoneticNorm(String s) {
      return s.replace(" ", "")
         .replace("_", "")
         .replace("-", "")
         .replace("ea", "i")
         .replace("ee", "i")
         .replace("ey", "i")
         .replace("ay", "ai")
         .replace("ck", "k")
         .replace("qu", "kw")
         .replace("sh", "s")
         .replace("ch", "c")
         .replace("ph", "f")
         .replace("ks", "x")
         .replace("c", "k")
         .replace("v", "w")
         .replace("e", "i")
         .replace("y", "i");
   }

   private static String normalizeFuzzy(String s) {
      return phoneticNorm(s);
   }

   private static float diceSimilarity(String a, String b) {
      if (a.length() < 2 || b.length() < 2) return 0.0F;
      Set<String> ba = new HashSet<>();
      for (int i = 0; i < a.length() - 1; i++) ba.add(a.substring(i, i + 2));
      int matches = 0;
      int totalB = b.length() - 1;
      for (int i = 0; i < totalB; i++) {
         if (ba.contains(b.substring(i, i + 2))) matches++;
      }
      return (2.0F * matches) / (ba.size() + totalB);
   }

   private static final Pattern TAG_PATTERN = Pattern.compile("\\[(ENABLE|DISABLE|TOGGLE|BIND|SET|INSPECT|CFG_LOAD|CFG_SAVE|RP_SET|RP_ENABLE|RP_DISABLE|THEME|CHAT|SCRIPT):([^\\]]+)\\]");
   private static final String SYSTEM_PROMPT =
      "Ты — встроенный AI-ассистент Lunarix Client (Minecraft 1.21.11). Отвечай кратко, понятно и на языке пользователя (українська/русский/English). НЕ используй эмодзи (шрифт игры их не отображает).\n"
      + "Ты видишь всю информацию о Minecraft (игрок, сервер, пинг, TPS, FPS, HP, броня, еда, координаты, мир, предметы, бинды, тема, конфиги, РП, модули).\n"
      + "СТРОГИЕ ПРАВИЛА:\n"
      + "1. Используй ТОЛЬКО точные имена модулей из 'Все модули' и ТОЛЬКО точные имена настроек/режимов из 'Детали' или 'INSPECTED'. НИКОГДА не выдумывай названия настроек. В 'Детали'/'INSPECTED' показаны ВСЕ настройки модуля: у каждой указано значение, тип и варианты {a|b|c}; пометка [hidden] значит, что настройка сейчас скрыта условием видимости (напр. зависит от режима) — её всё равно можно менять через SET.\n"
      + "2. Если нужного модуля нет в 'Детали' и тебе нужно узнать или изменить его настройки — выведи ТОЛЬКО тег [INSPECT:ИмяМодуля] (без текста), и ты сразу получишь все его точные настройки.\n"
      + "3. НИКОГДА не пиши что ты что-то включил/выключил/забиндил/изменил, если не вставил соответствующий тег действия в ответ. И НИКОГДА не пиши теги [...] как примеры в тексте — любой тег сразу выполняется в игре!\n"
      + "Теги действий (пиши вне <think>):\n"
      + "- [INSPECT:ИмяМодуля] (посмотреть все настройки модуля)\n"
      + "- [ENABLE:ИмяМодуля] | [DISABLE:ИмяМодуля] | [TOGGLE:ИмяМодуля]\n"
      + "- [BIND:ИмяМодуля=Клавиша] (напр. [BIND:KillAura=r] или [BIND:HitColor=none] чтобы снять бинд)\n"
      + "- [SET:ИмяМодуля:ИмяНастройки=Значение] (цвета как #RRGGBB, напр. [SET:WorldTweaks:Цвет тумана=#FF69B4], без кавычек; списки блоков: add:<id>/del:<id>/clear; бинды настроек: клавиша или none; позиции: x,y)\n"
      + "- [RP_SET:ИмяРП] | [RP_ENABLE:ИмяРП] | [RP_DISABLE:ИмяРП]\n"
      + "- [THEME:ИмяТемы] | [CFG_LOAD:ИмяКонфига] | [CFG_SAVE:ИмяКонфига] | [CHAT:команда_или_сообщение]\n"
      + "- [SCRIPT:имя_скрипта] - создать/перезаписать JS-скрипт во вкладке Scripts. Сразу после тега выведи код в блоке ```js ... ```. API: lx.log(), lx.setModule('Имя',true), lx.toggleModule('Имя'), lx.isModuleEnabled('Имя'), lx.playerPos(), lx.modules(); настройки скрипта: lx.addSetting('Название','toggle',true) | ('Сила','slider',5,0,10) | ('Режим','mode','a','a|b|c'), чтение lx.getSetting('Название'); колбэки function onTick(){}, onEnable(){}, onDisable(){}. Пример: [SCRIPT:autoscript]\n```js\nfunction onTick(){ if(moduleEnabled('Speed')) lx.log('speed on'); }\n```";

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
            // Check OpenRouter models list (0 tokens)
            Set<String> orIds = new HashSet<>();
            boolean orOk = false;
            try {
               HttpRequest req = HttpRequest.newBuilder(URI.create("https://openrouter.ai/api/v1/models"))
                  .timeout(Duration.ofSeconds(6))
                  .header("Authorization", "Bearer " + OPENROUTER_API_KEY)
                  .GET()
                  .build();
               HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
               if (resp.statusCode() == 200) {
                  orOk = true;
                  JsonObject obj = JsonParser.parseString(resp.body()).getAsJsonObject();
                  if (obj.has("data") && obj.get("data").isJsonArray()) {
                     for (JsonElement el : obj.getAsJsonArray("data")) {
                        if (el.isJsonObject() && el.getAsJsonObject().has("id")) {
                           orIds.add(el.getAsJsonObject().get("id").getAsString());
                        }
                     }
                  }
               }
            } catch (Exception ignored) {
            }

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
               if (opt.provider == Provider.OPENROUTER) {
                  opt.status = (orOk && (orIds.isEmpty() || orIds.contains(opt.id)))
                     ? ModelStatus.AVAILABLE : ModelStatus.UNAVAILABLE;
               } else if (opt.provider == Provider.GROQ) {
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
      streamGeminiInternal(prompt, onTextUpdate, onActionLog, onTokens, onError, onDone, 0);
   }

   private static void streamGeminiInternal(
      String prompt,
      Consumer<String> onTextUpdate,
      Consumer<String> onActionLog,
      IntConsumer onTokens,
      Consumer<String> onError,
      Runnable onDone,
      int depth
   ) {
      boolean chained = false;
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

            if (opt.provider == Provider.GROQ || opt.provider == Provider.OPENROUTER) {
               boolean isOr = opt.provider == Provider.OPENROUTER;
               String endpoint = isOr ? "https://openrouter.ai/api/v1/chat/completions" : "https://api.groq.com/openai/v1/chat/completions";
               String apiKey = isOr ? OPENROUTER_API_KEY : GROQ_API_KEY;
               boolean retriedPlain = isOr;
               while (true) {
                  try {
                     String bodyStr = buildGroqPayload(opt.id, prompt, !retriedPlain);
                     HttpRequest.Builder reqB = HttpRequest.newBuilder(URI.create(endpoint))
                        .timeout(Duration.ofSeconds(20))
                        .header("Content-Type", "application/json")
                        .header("Authorization", "Bearer " + apiKey);
                     if (isOr) {
                        reqB.header("HTTP-Referer", "https://lunarix.client")
                           .header("X-Title", "Lunarix Client");
                     }
                     HttpRequest req = reqB.POST(HttpRequest.BodyPublishers.ofString(bodyStr, StandardCharsets.UTF_8)).build();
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
                     String inspectData = collectInspectedModules(rawAcc.toString());
                     if (inspectData != null && depth < 2) {
                        onTextUpdate.accept("Проверяю настройки...");
                        chained = true;
                        streamGeminiInternal(prompt + "\n\n=== INSPECTED ===\n" + inspectData, onTextUpdate, onActionLog, onTokens, onError, onDone, depth + 1);
                        return;
                     }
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
                     String inspectData = collectInspectedModules(rawAcc.toString());
                     if (inspectData != null && depth < 2) {
                        onTextUpdate.accept("Проверяю настройки...");
                        chained = true;
                        streamGeminiInternal(prompt + "\n\n=== INSPECTED ===\n" + inspectData, onTextUpdate, onActionLog, onTokens, onError, onDone, depth + 1);
                        return;
                     }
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
         if (!chained) {
            onDone.run();
         }
      }
   }

   private static String collectInspectedModules(String raw) {
      String withoutThink = raw.replaceAll("(?s)<think>.*?</think>", "");
      int openThink = withoutThink.indexOf("<think>");
      if (openThink >= 0) withoutThink = withoutThink.substring(0, openThink);
      Matcher m = TAG_PATTERN.matcher(withoutThink);
      StringBuilder out = new StringBuilder();
      while (m.find()) {
         if ("INSPECT".equals(m.group(1))) {
            for (String part : m.group(2).split(",")) {
               String name = stripQuotes(part.trim());
               Module mod = findModule(name);
               if (mod == null) {
                  out.append(name).append(": не найден\n");
               } else {
                  out.append(formatModuleSettings(mod)).append("\n");
               }
            }
         }
      }
      return out.length() > 0 ? out.toString() : null;
   }

   private static String formatModuleSettings(Module m) {
      StringBuilder sb = new StringBuilder();
      sb.append(m.getName()).append("[").append(m.isEnabled() ? "ON" : "OFF");
      if (m.getKey() > 0) {
         sb.append(", key=").append(keyDisplayName(m.getKey()));
      }
      sb.append("](");
      List<Setting<?>> settings = m.getSettings();
      if (settings != null) {
         boolean first = true;
         for (Setting<?> s : settings) {
            if (!first) sb.append(", ");
            sb.append(describeSetting(s));
            first = false;
         }
      }
      sb.append(")");
      return sb.toString();
   }

   private static String describeSetting(Setting<?> s) {
      StringBuilder sb = new StringBuilder(s.getName());
      try {
         if (s instanceof BooleanSetting bs) {
            sb.append("=").append(bs.getValue());
         } else if (s instanceof BooleanSettingHud bh) {
            sb.append("=").append(bh.getValue());
         } else if (s instanceof GroupSetting gs) {
            sb.append("=").append(gs.getValue()).append(" [group]");
         } else if (s instanceof SliderSetting ss) {
            sb.append("=").append(ss.displayValue()).append("[").append(ss.min).append("..").append(ss.max).append("]");
         } else if (s instanceof ModeSetting ms) {
            sb.append("=").append(ms.getValue()).append("{").append(String.join("|", ms.values)).append("}");
         } else if (s instanceof ModeSettingHud mh) {
            sb.append("=").append(mh.getValue()).append("{").append(String.join("|", mh.values)).append("}");
         } else if (s instanceof ListSetting<?> ls) {
            sb.append("=").append(String.valueOf(ls.getValue()));
            if (ls.values != null && !ls.values.isEmpty()) {
               sb.append("{");
               boolean firstOpt = true;
               for (Object v : ls.values) {
                  if (!firstOpt) sb.append("|");
                  sb.append(String.valueOf(v));
                  firstOpt = false;
               }
               sb.append("}");
            }
         } else if (s instanceof ColorSetting cs) {
            sb.append("=#").append(String.format("%06X", cs.getValue() & 0xFFFFFF));
         } else if (s instanceof StringSetting str) {
            sb.append("=\"").append(str.getValue()).append("\"");
         } else if (s instanceof BindSetting bind) {
            Integer code = bind.getValue();
            sb.append("=").append(code != null && code > 0 ? keyDisplayName(code) : "none").append(" [bind]");
         } else if (s instanceof MultiBooleanSetting mb) {
            sb.append("=[");
            boolean firstOpt = true;
            for (BooleanSetting opt : mb.getValues()) {
               if (!firstOpt) sb.append(", ");
               sb.append(opt.getName()).append(":").append(opt.getValue());
               firstOpt = false;
            }
            sb.append("]");
         } else if (s instanceof BlockListSetting bl) {
            List<String> ids = bl.getValue();
            int count = ids == null ? 0 : ids.size();
            sb.append("=[").append(count).append(" id");
            if (ids != null && !ids.isEmpty()) {
               sb.append(": ");
               int shown = 0;
               for (String id : ids) {
                  if (shown++ >= 8) {
                     sb.append("…");
                     break;
                  }
                  if (shown > 1) sb.append(", ");
                  sb.append(BlockListSetting.shortName(id));
               }
            }
            sb.append("]");
         } else if (s instanceof DragSetting dg) {
            Vector2f v = dg.getValue();
            sb.append("=[").append(v == null ? "?" : String.format(Locale.ROOT, "%.0f,%.0f", v.x, v.y)).append("]");
         } else if (s instanceof PixelGridSetting pg) {
            sb.append("=[grid ").append(pg.size).append("x").append(pg.size).append("]");
         } else if (s instanceof ButtonSetting) {
            sb.append(" [button]");
         } else if (s instanceof DelimiterSetting) {
            sb.append(" [label]");
         }
      } catch (Throwable ignored) {
      }
      try {
         if (!s.getVisible().get() || !s.isGuiVisible()) {
            sb.append(" [hidden]");
         }
      } catch (Throwable ignored) {
      }
      return sb.toString();
   }

   private static void processStreamChunk(
      String currentRaw, Set<String> executedTags, Consumer<String> onTextUpdate, Consumer<String> onActionLog
   ) {
      String withoutThink = currentRaw.replaceAll("(?s)<think>.*?</think>", "");
      int openThink = withoutThink.indexOf("<think>");
      if (openThink >= 0) withoutThink = withoutThink.substring(0, openThink);

      final String rawForActions = withoutThink;
      Matcher m = TAG_PATTERN.matcher(withoutThink);
      while (m.find()) {
         String fullTag = m.group(0);
         if (executedTags.add(fullTag)) {
            String type = m.group(1);
            String arg = m.group(2).trim();
            class_310.method_1551().execute(() -> {
               String result = executeAction(type, arg, rawForActions);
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

   private static String handleScriptWrite(String arg, String raw) {
      ru.mentions.utils.script.ScriptManager sm = ru.mentions.utils.script.ScriptManager.INSTANCE;
      String name = stripQuotes(arg == null ? "" : arg.trim());
      if (name.isEmpty()) {
         return "Укажи имя скрипта: [SCRIPT:name.js] + код в блоке ```js";
      }

      int tagIdx = 0;
      if (raw != null) {
         Matcher tm = Pattern.compile("\\[SCRIPT:" + Pattern.quote(arg.trim()) + "\\]", Pattern.CASE_INSENSITIVE).matcher(raw);
         if (tm.find()) {
            tagIdx = tm.end();
         }
      }

      String code = null;
      if (raw != null) {
         int fence = raw.indexOf("```", tagIdx);
         if (fence >= 0) {
            int codeStart = raw.indexOf('\n', fence);
            codeStart = codeStart < 0 ? fence + 3 : codeStart + 1;
            int codeEnd = raw.indexOf("```", codeStart);
            code = codeEnd > codeStart ? raw.substring(codeStart, codeEnd) : raw.substring(codeStart);
            code = code.replaceFirst("(?i)^\\s*(js|javascript|java)\\s*\\r?\\n", "");
         }
      }

      if (code == null || code.trim().isEmpty()) {
         return "Скрипт " + name + ": нужен код в блоке ```js ... ``` сразу после тега [SCRIPT:...]";
      }

      String safe = name.replaceAll("[^\\w\\-\\.]", "_");
      if (safe.toLowerCase().endsWith(".js")) {
         safe = safe.substring(0, safe.length() - 3);
      }

      if (safe.isBlank()) {
         return "Некорректное имя скрипта";
      }

      sm.writeScript(safe, code);
      String err = ru.mentions.utils.script.ScriptRuntime.validate(code);
      if (err != null) {
         sm.setLastError(safe, err);
         return "Скрипт " + safe + " сохранён, но ошибка синтаксиса: " + err;
      }

      sm.setLastError(safe, null);
      if (sm.isRunning(safe)) {
         sm.reload(safe);
      }

      return "Скрипт " + safe + " создан. Включи его во вкладке Scripts (переключатель на карточке).";
   }

   private static String executeAction(String type, String arg, String raw) {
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
            case "INSPECT": {
               return null;
            }
            case "TOGGLE": {
               Module m = findModule(arg);
               if (m != null) {
                  m.toggle();
                  return (m.isEnabled() ? "Вкл: " : "Выкл: ") + m.getName();
               }
               return "Не найден модуль: " + arg;
            }
            case "BIND": {
               int eq = arg.indexOf('=');
               if (eq <= 0) eq = arg.indexOf(':');
               if (eq <= 0) return "Неверный формат BIND: " + arg;
               String modName = stripQuotes(arg.substring(0, eq).trim());
               String keyArg = stripQuotes(arg.substring(eq + 1).trim()).toLowerCase(Locale.ROOT);
               Module m = findModule(modName);
               if (m == null) return "Не найден модуль: " + modName;
               if (keyArg.equals("none") || keyArg.equals("reset") || keyArg.equals("off") || keyArg.equals("-")) {
                  m.setKey(-1);
                  return "Бинд снят: " + m.getName();
               }
               int code = parseKeyCode(keyArg);
               if (code <= 0) return "Неизвестная клавиша: " + keyArg;
               m.setKey(code);
               return "Бинд: " + m.getName() + " -> " + keyDisplayName(code);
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
            case "SCRIPT": {
               return handleScriptWrite(arg, raw);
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
               int eq = arg.indexOf('=', colon + 1);
               if (colon <= 0) return "Неверный формат SET: " + arg;
               if (eq <= colon) {
                  eq = arg.lastIndexOf(':');
                  if (eq <= colon) return "Неверный формат SET: " + arg;
               }
               String modName = stripQuotes(arg.substring(0, colon).trim());
               String setName = stripQuotes(arg.substring(colon + 1, eq).trim());
               String valStr = stripQuotes(arg.substring(eq + 1).trim());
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
                  String optName = stripQuotes(parts[0].trim());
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
                  return "Нет опции " + optName + " в " + m.getName() + "." + s.getName();
               } else if (s instanceof BooleanSettingHud bh) {
                  boolean b = parseBool(valStr, !bh.getValue());
                  bh.set(b);
                  return m.getName() + "." + s.getName() + " = " + b;
               } else if (s instanceof GroupSetting gs) {
                  boolean b = parseBool(valStr, !gs.getValue());
                  gs.set(b);
                  return m.getName() + "." + s.getName() + " = " + b;
               } else if (s instanceof ModeSettingHud mh) {
                  for (String opt : mh.values) {
                     if (opt.equalsIgnoreCase(valStr) || ru.mentions.utils.RussianUi.text(opt).equalsIgnoreCase(valStr)) {
                        mh.set(opt);
                        return m.getName() + "." + s.getName() + " = " + opt;
                     }
                  }
                  return "Нет режима " + valStr + " в " + m.getName();
               } else if (s instanceof ListSetting<?> ls) {
                  if (ls.values != null) {
                     for (Object opt : ls.values) {
                        if (String.valueOf(opt).equalsIgnoreCase(valStr)) {
                           ls.setAsObject(opt);
                           return m.getName() + "." + s.getName() + " = " + String.valueOf(opt);
                        }
                     }
                  }
                  return "Нет значения " + valStr + " в " + m.getName() + "." + s.getName();
               } else if (s instanceof BindSetting bind) {
                  String keyArg = valStr.toLowerCase(Locale.ROOT);
                  if (keyArg.equals("none") || keyArg.equals("reset") || keyArg.equals("off") || keyArg.equals("-")) {
                     bind.set(-1);
                     return m.getName() + "." + s.getName() + " = none";
                  }
                  int code = parseKeyCode(keyArg);
                  if (code <= 0) return "Неизвестная клавиша: " + keyArg;
                  bind.set(code);
                  return m.getName() + "." + s.getName() + " = " + keyDisplayName(code);
               } else if (s instanceof BlockListSetting bl) {
                  String v = valStr.trim();
                  if (v.equalsIgnoreCase("clear") || v.equalsIgnoreCase("reset")) {
                     bl.getValue().clear();
                     return m.getName() + "." + s.getName() + " очищен";
                  }
                  String op = null;
                  String rest = v;
                  int sp = v.indexOf(':');
                  if (sp > 0) {
                     op = v.substring(0, sp).trim().toLowerCase(Locale.ROOT);
                     rest = v.substring(sp + 1).trim();
                  }
                  if ("add".equals(op) || "del".equals(op) || "remove".equals(op) || op == null) {
                     if (op == null && rest.contains(",")) {
                        bl.getValue().clear();
                        for (String id : rest.split(",")) {
                           bl.addId(id.trim());
                        }
                        return m.getName() + "." + s.getName() + " = " + bl.getValue().size() + " id";
                     }
                     if ("del".equals(op) || "remove".equals(op)) {
                        String nid = BlockListSetting.normalize(rest);
                        if (nid != null) {
                           bl.remove(nid);
                        }
                        return m.getName() + "." + s.getName() + " -= " + rest;
                     }
                     boolean added = bl.addId(rest);
                     String nid = BlockListSetting.normalize(rest);
                     return added
                        ? m.getName() + "." + s.getName() + " += " + (nid != null ? BlockListSetting.shortName(nid) : rest)
                        : m.getName() + "." + s.getName() + " уже содержит/неверный id: " + rest;
                  }
                  return "Формат: add:<id>, del:<id> или clear для " + m.getName() + "." + s.getName();
               } else if (s instanceof DragSetting dg) {
                  String[] xy = valStr.split("[,;\\s]+");
                  if (xy.length >= 2) {
                     try {
                        float px = Float.parseFloat(xy[0].trim());
                        float py = Float.parseFloat(xy[1].trim());
                        dg.set(new Vector2f(px, py));
                        return m.getName() + "." + s.getName() + " = " + px + "," + py;
                     } catch (Exception ignored) {
                     }
                  }
                  return "Формат: x,y для " + m.getName() + "." + s.getName();
               }
               return "Неподдерживаемая настройка: " + s.getName();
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

   private static String stripQuotes(String s) {
      if (s.length() >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
         return s.substring(1, s.length() - 1).trim();
      }
      return s;
   }

   private static int parseKeyCode(String raw) {
      String k = raw.trim().toLowerCase(Locale.ROOT).replace(" ", ".");
      if (k.equals("rshift")) k = "right.shift";
      else if (k.equals("lshift") || k.equals("shift")) k = "left.shift";
      else if (k.equals("rctrl") || k.equals("rcontrol")) k = "right.control";
      else if (k.equals("lctrl") || k.equals("ctrl") || k.equals("control")) k = "left.control";
      else if (k.equals("ralt")) k = "right.alt";
      else if (k.equals("lalt") || k.equals("alt")) k = "left.alt";
      else if (k.equals("esc")) k = "escape";
      else if (k.equals("del")) k = "delete";
      try {
         class_306 key = class_3675.method_15981("key.keyboard." + k);
         return key.method_1444();
      } catch (Exception ignored) {
         return -1;
      }
   }

   private static String keyDisplayName(int code) {
      try {
         return class_307.field_1668.method_1447(code).method_27445().getString();
      } catch (Exception ignored) {
         return String.valueOf(code);
      }
   }

   private static Module findModule(String name) {
      String clean = stripQuotes(name.trim());
      String norm = clean.replace(" ", "");
      for (Module m : Client.get().moduleManager().values()) {
         if (m.getName().equalsIgnoreCase(clean)
            || m.getBigName().equalsIgnoreCase(clean)
            || m.getName().equalsIgnoreCase(norm)) {
            return m;
         }
      }
      String fuzzy = normalizeFuzzy(clean.toLowerCase(Locale.ROOT));
      for (Module m : Client.get().moduleManager().values()) {
         if (normalizeFuzzy(m.getName().toLowerCase(Locale.ROOT)).equals(fuzzy)) {
            return m;
         }
      }
      return null;
   }

   private static Setting<?> findSetting(Module m, String name) {
      String trimmed = stripQuotes(name.trim());
      String norm = trimmed.replace(" ", "");
      for (Setting<?> s : m.getSettings()) {
         if (s.getName().equalsIgnoreCase(trimmed)
            || (s.getDisplayName() != null && s.getDisplayName().equalsIgnoreCase(trimmed))
            || ru.mentions.utils.RussianUi.text(s.getName()).equalsIgnoreCase(trimmed)
            || s.getName().replace(" ", "").equalsIgnoreCase(norm)) {
            return s;
         }
      }
      String fuzzy = normalizeFuzzy(trimmed.toLowerCase(Locale.ROOT));
      for (Setting<?> s : m.getSettings()) {
         if (normalizeFuzzy(s.getName().toLowerCase(Locale.ROOT)).equals(fuzzy)) {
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
