package ru.mentions.screen;

import java.awt.Color;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_342;
import net.minecraft.class_4185;
import net.minecraft.class_437;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.render.RenderUtil;

@Environment(EnvType.CLIENT)
public class AiAgentScreen extends class_437 {
   private static final List<AiAgentPanel.ChatMsg> HISTORY = new ArrayList<>();

   private final class_437 parent;
   private class_342 inputField;
   private class_4185 sendBtn;
   private class_4185 closeBtn;
   private boolean thinking = false;

   private int winX = -1;
   private int winY = -1;
   private final int winW = 320;
   private final int winH = 250;
   private boolean dragging = false;
   private int dragOffX = 0;
   private int dragOffY = 0;

   public AiAgentScreen(class_437 parent) {
      super(class_2561.method_43470("Lunarix AI"));
      this.parent = parent;
      AiAgentPanel.loadDailyTokens();
      if (HISTORY.isEmpty()) {
         HISTORY.add(new AiAgentPanel.ChatMsg(true, "Привет! Я маскот-ассистент Lunarix. Спрашивай про модули, конфиги или сервер!"));
      }
   }

   @Override
   protected void method_25426() {
      if (this.winX < 0 || this.winY < 0) {
         this.winX = Math.max(12, this.field_22789 - this.winW - 24);
         this.winY = Math.max(16, (this.field_22790 - this.winH) / 2);
      }

      this.inputField = new class_342(this.field_22793, this.winX + 10, this.winY + this.winH - 28, this.winW - 86, 18, class_2561.method_43470("Запрос..."));
      this.inputField.method_1880(300);
      this.method_37063(this.inputField);

      this.sendBtn = class_4185.method_46430(class_2561.method_43470("OK"), btn -> this.sendPrompt())
         .method_46434(this.winX + this.winW - 72, this.winY + this.winH - 28, 34, 18)
         .method_46431();
      this.closeBtn = class_4185.method_46430(class_2561.method_43470("X"), btn -> class_310.method_1551().method_1507(this.parent))
         .method_46434(this.winX + this.winW - 34, this.winY + this.winH - 28, 24, 18)
         .method_46431();
      this.method_37063(this.sendBtn);
      this.method_37063(this.closeBtn);
   }

   private void syncWidgetPositions() {
      if (this.inputField != null) {
         this.inputField.method_46421(this.winX + 10);
         this.inputField.method_46419(this.winY + this.winH - 28);
      }
      if (this.sendBtn != null) {
         this.sendBtn.method_46421(this.winX + this.winW - 72);
         this.sendBtn.method_46419(this.winY + this.winH - 28);
      }
      if (this.closeBtn != null) {
         this.closeBtn.method_46421(this.winX + this.winW - 34);
         this.closeBtn.method_46419(this.winY + this.winH - 28);
      }
   }

   @Override
   public boolean method_25402(class_11909 click, boolean doubled) {
      double mx = click.comp_4798();
      double my = click.comp_4799();
      if (click.method_74245() == 0 && mx >= this.winX && mx <= this.winX + this.winW && my >= this.winY && my <= this.winY + 28) {
         this.dragging = true;
         this.dragOffX = (int)mx - this.winX;
         this.dragOffY = (int)my - this.winY;
         return true;
      }
      return super.method_25402(click, doubled);
   }

   @Override
   public boolean method_25403(class_11909 click, double deltaX, double deltaY) {
      if (this.dragging) {
         this.winX = Math.max(4, Math.min(this.field_22789 - this.winW - 4, (int)click.comp_4798() - this.dragOffX));
         this.winY = Math.max(4, Math.min(this.field_22790 - this.winH - 4, (int)click.comp_4799() - this.dragOffY));
         this.syncWidgetPositions();
         return true;
      }
      return super.method_25403(click, deltaX, deltaY);
   }

   @Override
   public boolean method_25406(class_11909 click) {
      this.dragging = false;
      return super.method_25406(click);
   }

   private void sendPrompt() {
      if (this.thinking || this.inputField == null) {
         return;
      }
      String q = this.inputField.method_1882().trim();
      if (q.isEmpty()) {
         return;
      }

      this.inputField.method_1852("");
      HISTORY.add(new AiAgentPanel.ChatMsg(false, q));
      AiAgentPanel.ChatMsg aiMsg = new AiAgentPanel.ChatMsg(true, "...");
      HISTORY.add(aiMsg);
      this.thinking = true;

      String contextPrompt = AiAgentPanel.buildClientContext(HISTORY, q);
      new Thread(() -> AiAgentPanel.streamGemini(
         contextPrompt,
         chunkText -> class_310.method_1551().execute(() -> aiMsg.text = chunkText),
         actionLog -> class_310.method_1551().execute(() -> {
            int idx = HISTORY.indexOf(aiMsg);
            AiAgentPanel.ChatMsg logMsg = new AiAgentPanel.ChatMsg(true, "[>] " + actionLog);
            if (idx >= 0) HISTORY.add(idx, logMsg);
            else HISTORY.add(logMsg);
         }),
         AiAgentPanel::addTokens,
         err -> class_310.method_1551().execute(() -> aiMsg.text = "§c" + err),
         () -> class_310.method_1551().execute(() -> this.thinking = false)
      ), "Lunarix-AI-Agent").start();
   }

   private void drawMascotIcon(class_332 context, int x, int y, int size, int accent) {
      // Cute mascot head + glowing eyes + antenna
      context.method_25294(x + size / 2 - 1, y - 3, x + size / 2 + 1, y, accent);
      context.method_25294(x, y, x + size, y + size, new Color(26, 30, 46, 255).getRGB());
      context.method_25294(x, y, x + size, y + 1, accent);
      context.method_25294(x, y + size - 1, x + size, y + size, accent);
      int eyeY = y + size / 3;
      context.method_25294(x + 3, eyeY, x + 5, eyeY + 3, accent);
      context.method_25294(x + size - 5, eyeY, x + size - 3, eyeY + 3, accent);
   }

   @Override
   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      int accent = ColorUtil.client();
      int bg = ColorUtil.multDark(ColorUtil.background(), 0.85F);

      RenderUtil.Render2D.glow(this.winX, this.winY, this.winW, this.winH, ColorUtil.replAlpha(accent, 0.16F), 10.0F, 12.0F, 1.0F);
      RenderUtil.Blur.blur(this.winX, this.winY, this.winW, this.winH, 0.75F, 10.0F, ColorUtil.replAlpha(bg, 0.92F));
      RenderUtil.Render2D.outline(this.winX, this.winY, this.winW, this.winH, 1.0F, ColorUtil.replAlpha(accent, 0.45F), 10.0F);

      // Mascot Header (draggable)
      this.drawMascotIcon(context, this.winX + 10, this.winY + 8, 14, accent);
      context.method_51433(this.field_22793, "§fLunarix §bAI Mascot §7(перетащи)", this.winX + 30, this.winY + 11, -1, true);

      // Unlimited token counter
      int barW = this.winW - 20;
      int barX = this.winX + 10;
      int barY = this.winY + 29;
      int tokensNow = AiAgentPanel.getUsedTokens();
      RenderUtil.Render2D.rect(barX, barY, barW, 3.5F, ColorUtil.replAlpha(accent, 0.45F), 1.5F);
      String limitText = "§7Токены: §f" + tokensNow + " §a(безлимит)";
      context.method_51433(this.field_22793, limitText, barX, barY + 8, -1, true);

      // Chat messages with mascot icon next to AI messages
      int boxTop = this.winY + 48;
      int boxBottom = this.winY + this.winH - 34;
      RenderUtil.Render2D.rect(this.winX + 8, boxTop, this.winW - 16, boxBottom - boxTop, new Color(0, 0, 0, 75).getRGB(), 6.0F);

      int y = boxTop + 6;
      float maxW = this.winW - 44.0F;
      List<String> lines = new ArrayList<>();
      List<Boolean> lineIsAi = new ArrayList<>();
      List<Boolean> lineFirst = new ArrayList<>();
      for (AiAgentPanel.ChatMsg m : HISTORY) {
         String prefix = m.isAi ? "" : "§eВы: §f";
         List<String> wrapped = AiAgentPanel.wrapText(prefix + m.text, maxW, s -> (float)this.field_22793.method_1727(s));
         for (int j = 0; j < wrapped.size(); j++) {
            lines.add(wrapped.get(j));
            lineIsAi.add(m.isAi);
            lineFirst.add(j == 0);
         }
      }
      int maxLines = Math.max(1, (boxBottom - boxTop - 16) / 11);
      int start = Math.max(0, lines.size() - maxLines);
      for (int i = start; i < lines.size(); i++) {
         boolean ai = lineIsAi.get(i);
         if (ai && lineFirst.get(i)) {
            this.drawMascotIcon(context, this.winX + 14, y - 1, 10, accent);
         }
         String prefixCol = ai ? (lines.get(i).startsWith("⚙") ? "§b" : "§f") : "";
         context.method_51433(this.field_22793, prefixCol + lines.get(i), this.winX + (ai ? 28 : 14), y, -1, true);
         y += 11;
      }

      if (this.thinking) {
         this.drawMascotIcon(context, this.winX + 14, boxBottom - 14, 10, accent);
         context.method_51433(this.field_22793, "§bГенерирую...", this.winX + 28, boxBottom - 13, -1, true);
      }

      super.method_25394(context, mouseX, mouseY, delta);
   }
}
