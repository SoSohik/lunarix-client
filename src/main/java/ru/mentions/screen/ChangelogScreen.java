package ru.mentions.screen;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_11905;
import net.minecraft.class_11908;
import net.minecraft.class_11909;
import net.minecraft.class_2561;
import net.minecraft.class_332;
import net.minecraft.class_437;
import ru.mentions.utils.animation.Animation;
import ru.mentions.utils.animation.Easings;
import ru.mentions.utils.annotation.IMinecraft;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.math.MathUtil;
import ru.mentions.utils.other.GuiSounds;
import ru.mentions.utils.render.Draw;
import ru.mentions.utils.render.Render2D;
import ru.mentions.utils.render.RenderUtil;
import ru.mentions.utils.render.Scissor;
import ru.mentions.utils.render.ScreenBlur;
import ru.mentions.utils.render.font.Fonts;
import ru.mentions.window.DualWindowService;

@Environment(EnvType.CLIENT)
public class ChangelogScreen extends class_437 implements IMinecraft {
   private final class_437 parent;
   private final Animation alpha = new Animation();
   private float scaleFix = 1.0F;
   private float mouseX;
   private float mouseY;
   private float scroll = 0.0F;
   private float scrollTarget = 0.0F;
   private final Animation closeHover = new Animation();

   private record ChangeItem(String title, String desc, int tagColor) {}
   private final List<ChangeItem> items = new ArrayList<>();

   public ChangelogScreen(class_437 parent) {
      super(class_2561.method_43470("Changelog"));
      this.parent = parent;
      this.initItems();
   }

   private void initItems() {
      int cBlue = ColorUtil.getColor(80, 160, 255);
      int cPurple = ColorUtil.getColor(180, 110, 255);
      int cOrange = ColorUtil.getColor(255, 165, 70);
      int cGreen = ColorUtil.getColor(90, 225, 130);

      this.items.add(new ChangeItem(
         "Client Release v2.0",
         "Global update 2.0: pet Vuglyk, enhanced 3D visuals, performance optimizations and combat stability.",
         cPurple
      ));
      this.items.add(new ChangeItem(
         "New Companion — Pet Vuglyk",
         "Full 3D animated model with skeletal physics, following, emotions, sofa chill and popcorn eating during PvP.",
         cOrange
      ));
      this.items.add(new ChangeItem(
         "Fixed Custom 3D Shader Sky",
         "Fixed sky anchoring to 3D world sphere: shader sky is now permanently anchored in celestial space.",
         cBlue
      ));
      this.items.add(new ChangeItem(
         "New Kill Effects Shaders",
         "Custom animated kill shaders: Impact, Inferno, Lightning, Shockwave, Shatter, Spirit, Vortex.",
         cOrange
      ));
      this.items.add(new ChangeItem(
         "WorldTweaks & Dynamic Ambience",
         "Full time and atmospheric lighting synchronization for Dawn, Day, Dusk, Night, and Sunset modes.",
         cGreen
      ));
      this.items.add(new ChangeItem(
         "Timer & EdgeJump & OpenWalls",
         "World tick speed manipulation, automatic edge block jumping, and wall outline reveals.",
         cBlue
      ));
      this.items.add(new ChangeItem(
         "Backtrack & AutoDodge & AutoCart",
         "Enemy position tracking, automatic block-dodge against splash potions, and automatic minecart tactics.",
         cOrange
      ));
      this.items.add(new ChangeItem(
         "StaffAlert & TotemPopNotifier",
         "Real-time online staff/moderator alerts and animated totem pop notifications.",
         cPurple
      ));
      this.items.add(new ChangeItem(
         "AutoAuth & RP Spoofer & Proxy",
         "Automatic server login, resource pack spoofing/bypassing, and built-in proxy support.",
         cGreen
      ));
      this.items.add(new ChangeItem(
         "Potion Combiner & Hit Effects",
         "Automatic inventory potion stacking/combining and animated hit bubble particles.",
         cBlue
      ));
      this.items.add(new ChangeItem(
         "Animations & Visuals (MotionBlur, BodyGlow, HitBubble)",
         "Smooth chat/hotbar animations, motion blur, customizable player body glow, and hit bubble particles.",
         cPurple
      ));
      this.items.add(new ChangeItem(
         "World Color, No Pitch Limit & Hand Aura",
         "Custom world color grading in World Tweaks, 360-degree pitch camera freedom, and hand aura effects.",
         cGreen
      ));
   }

   @Override
   public void method_25420(class_332 context, int mouseX, int mouseY, float delta) {
   }

   @Override
   protected void method_25426() {
      this.alpha.set(0.0);
      this.alpha.run(1.0, 0.35, Easings.CUBIC_OUT);
      this.scroll = 0.0F;
      this.scrollTarget = 0.0F;
   }

   @Override
   public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
      if (!DualWindowService.isCleanPass()) {
         float targetScale = 2.0F;
         float currentScale = (float)mc.method_22683().method_4495();
         this.scaleFix = targetScale / currentScale;
         this.mouseX = (float)mouseX / this.scaleFix;
         this.mouseY = (float)mouseY / this.scaleFix;
         this.alpha.update();

         int screenW = (int)((float)mc.method_22683().method_4486() / this.scaleFix);
         int screenH = (int)((float)mc.method_22683().method_4502() / this.scaleFix);

         if (this.parent != null) {
            this.parent.method_25394(context, mouseX, mouseY, delta);
         } else {
            MainMenuScreen.renderMenuBg(screenW, screenH, (float)this.alpha.get(), this.mouseX, this.mouseY);
         }

         if (context != null) {
            context.method_51448().pushMatrix();
         }

         Render2D.beginOverlay();
         float alphaVal = (float)this.alpha.get();

         ScreenBlur.capture(1);
         RenderUtil.Blur.blur(0.0F, 0.0F, (float)screenW, (float)screenH, alphaVal * 0.85F, ColorUtil.getColor(0, alphaVal * 0.45F));
         RenderUtil.Render2D.rect(0.0F, 0.0F, (float)screenW, (float)screenH, ColorUtil.getColor(10, 12, 18, alphaVal * 0.65F));

         // Окно чейнджлога
         float modalW = Math.min(480.0F, (float)screenW - 40.0F);
         float modalH = Math.min(360.0F, (float)screenH - 50.0F);
         float modalX = ((float)screenW - modalW) / 2.0F;
         float modalY = ((float)screenH - modalH) / 2.0F;

         // Тень и карточка
         Draw.glow(modalX - 2.0F, modalY - 2.0F, modalW + 4.0F, modalH + 4.0F, ColorUtil.client(), 12.0F, 16.0F, alphaVal * 0.25F);
         Draw.rect(modalX, modalY, modalW, modalH, ColorUtil.getColor(16, 18, 26, alphaVal * 0.94F), 10.0F);
         Draw.outline(modalX, modalY, modalW, modalH, 1.0F, ColorUtil.getColor(255, 255, 255, alphaVal * 0.1F), 10.0F);

         // Заголовок модального окна с крупной версией
         float headerH = 72.0F;
         Fonts.sf_medium.draw("CHANGELOG", modalX + 18.0F, modalY + 12.0F, 8.5F, ColorUtil.getColor(255, 255, 255, alphaVal * 0.45F));
         Fonts.sf_bold.draw("v2.0", modalX + 17.0F, modalY + 24.0F, 26.0F, ColorUtil.getColor(255, 255, 255, alphaVal));
         String updateTag = "GLOBAL UPDATE";
         Fonts.sf_medium.draw(updateTag, modalX + modalW - 18.0F - Fonts.sf_medium.getWidth(updateTag, 7.5F), modalY + 16.0F, 7.5F, ColorUtil.replAlpha(ColorUtil.client(), alphaVal * 0.9F));
         Fonts.sf_regular.draw(this.items.size() + " improvements & fixes", modalX + 18.0F, modalY + 56.0F, 8.5F, ColorUtil.getColor(170, 175, 190, alphaVal * 0.8F));

         // Кнопка закрытия (крестик)
         float closeBtnX = modalX + modalW - 28.0F;
         float closeBtnY = modalY + 12.0F;
         boolean closeHovered = MathUtil.isHovered(this.mouseX, this.mouseY, closeBtnX - 4.0F, closeBtnY - 2.0F, 20.0F, 20.0F);
         this.closeHover.update();
         this.closeHover.run(closeHovered ? 1.0 : 0.0, 0.2, Easings.QUAD_OUT);
         float ch = this.closeHover.get();
         Draw.rect(closeBtnX - 4.0F, closeBtnY - 2.0F, 20.0F, 20.0F, ColorUtil.getColor(255, 255, 255, alphaVal * (0.05F + ch * 0.15F)), 6.0F);
         Fonts.sf_bold.drawCentered("✕", closeBtnX + 6.0F, closeBtnY + 8.0F, 10.0F, ColorUtil.getColor(255, 255, 255, alphaVal * (0.6F + ch * 0.4F)));

         Draw.rect(modalX + 16.0F, modalY + headerH, modalW - 32.0F, 1.0F, ColorUtil.getColor(255, 255, 255, alphaVal * 0.07F));

         // Скроллинг списка изменений
         this.scroll = MathUtil.clamp(MathUtil.lerp(this.scroll, this.scrollTarget, 0.22F), 0.0F, this.maxScroll());
         float contentX = modalX + 16.0F;
         float contentY = modalY + headerH + 10.0F;
         float contentW = modalW - 32.0F;
         float contentH = modalH - headerH - 20.0F;

         Scissor.enable(contentX, contentY, contentW, contentH, 2.0F);

         float itemY = contentY - this.scroll;
         for (ChangeItem item : this.items) {
            float cardH = 46.0F;
            if (itemY + cardH >= contentY - 10.0F && itemY <= contentY + contentH + 10.0F) {
               Draw.rect(contentX, itemY, contentW, cardH, ColorUtil.getColor(24, 27, 38, alphaVal * 0.7F), 6.0F);
               Draw.rect(contentX, itemY, 3.0F, cardH, ColorUtil.replAlpha(item.tagColor, alphaVal), 2.0F);

               Fonts.sf_bold.draw(item.title, contentX + 12.0F, itemY + 11.0F, 11.0F, ColorUtil.getColor(255, 255, 255, alphaVal));
               Fonts.sf_regular.draw(item.desc, contentX + 12.0F, itemY + 28.0F, 9.0F, ColorUtil.getColor(170, 175, 190, alphaVal));
            }
            itemY += cardH + 6.0F;
         }

         float totalHeight = (float)this.items.size() * 52.0F;
         float maxScroll = Math.max(0.0F, totalHeight - contentH);
         this.scrollTarget = Math.max(0.0F, Math.min(maxScroll, this.scrollTarget));
         this.scroll = Math.min(this.scroll, maxScroll);

         Scissor.disable();

         // Скроллбар
         if (maxScroll > 0.0F) {
            float barH = Math.max(20.0F, contentH * (contentH / totalHeight));
            float barY = contentY + (this.scroll / maxScroll) * (contentH - barH);
            Draw.rect(modalX + modalW - 8.0F, barY, 3.0F, barH, ColorUtil.getColor(255, 255, 255, alphaVal * 0.25F), 1.5F);
         }

         Render2D.endOverlay();
         if (context != null) {
            context.method_51448().popMatrix();
         }
      }
   }

   @Override
   public boolean method_25402(class_11909 click, boolean doubled) {
      float mx = (float)(click.comp_4798() / (double)this.scaleFix);
      float my = (float)(click.comp_4799() / (double)this.scaleFix);
      if (click.method_74245() == 0) {
         int screenW = (int)((float)mc.method_22683().method_4486() / this.scaleFix);
         int screenH = (int)((float)mc.method_22683().method_4502() / this.scaleFix);
         float modalW = Math.min(480.0F, (float)screenW - 40.0F);
         float modalH = Math.min(360.0F, (float)screenH - 50.0F);
         float modalX = ((float)screenW - modalW) / 2.0F;
         float modalY = ((float)screenH - modalH) / 2.0F;

         // Кнопка закрытия
         float closeBtnX = modalX + modalW - 28.0F;
         float closeBtnY = modalY + 12.0F;
         if (MathUtil.isHovered(mx, my, closeBtnX - 4.0F, closeBtnY - 2.0F, 20.0F, 20.0F) || !MathUtil.isHovered(mx, my, modalX, modalY, modalW, modalH)) {
            GuiSounds.click();
            this.closeScreen();
            return true;
         }
      }
      return super.method_25402(click, doubled);
   }

   private float maxScroll() {
      int screenW = (int)((float)mc.method_22683().method_4486() / this.scaleFix);
      int screenH = (int)((float)mc.method_22683().method_4502() / this.scaleFix);
      float modalW = Math.min(480.0F, (float)screenW - 40.0F);
      float modalH = Math.min(360.0F, (float)screenH - 50.0F);
      float headerH = 72.0F;
      float contentH = modalH - headerH - 20.0F;
      float totalHeight = (float)this.items.size() * 52.0F;
      return Math.max(0.0F, totalHeight - contentH);
   }

   @Override
   public boolean method_25401(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (verticalAmount != 0.0) {
         this.scrollTarget = MathUtil.clamp(this.scrollTarget - (float)(verticalAmount * 16.0), 0.0F, this.maxScroll());
      }
      return true;
   }

   @Override
   public boolean method_25404(class_11908 key) {
      if (key.comp_4795() == 256) { // ESC
         this.closeScreen();
         return true;
      }
      return super.method_25404(key);
   }

   private void closeScreen() {
      mc.method_1507(this.parent);
   }

   @Override
   public boolean method_25421() {
      return false;
   }
}
