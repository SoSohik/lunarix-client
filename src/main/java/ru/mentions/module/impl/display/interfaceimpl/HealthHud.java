package ru.mentions.module.impl.display.interfaceimpl;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_310;
import ru.mentions.module.api.settings.impl.DragSetting;
import ru.mentions.module.impl.display.InterFace;
import ru.mentions.theme.ThemeColor;
import ru.mentions.utils.colors.ColorUtil;
import ru.mentions.utils.render.Draw;
import ru.mentions.utils.render.RenderUtil;
import ru.mentions.utils.render.font.Font;
import ru.mentions.utils.render.font.Fonts;

@Environment(EnvType.CLIENT)
public class HealthHud implements element {
   private static final class_310 mc = class_310.method_1551();

   @Override
   public void onRender(DragSetting dragSetting, InterFace interFace) {
      if (mc.field_1724 != null) {
         float s = interFace.sizeHud.getValue() * 1.05F;
         float size = 17.5F * s;
         float radius = 5.0F * s;
         float x = dragSetting.position.x;
         float y = dragSetting.position.y;
         float hudAlpha = interFace.alphaHUD.getValue();
         Draw.glow(x, y, size, size - 0.5F, ColorUtil.getColor(0, 0.12F), radius, 8.0F, 1.0F);
         RenderUtil.Blur.blur(x, y, size, size, 1.0F, radius, ColorUtil.replAlpha(ColorUtil.background(), hudAlpha));
         Draw.outline(x, y, size, size, 0.75F, ThemeColor.getOutlineColor(0.08F), radius);
         float hp = mc.field_1724.method_6032();
         float maxHp = Math.max(1.0F, mc.field_1724.method_6063());
         float pct = Math.max(0.0F, Math.min(1.0F, hp / maxHp));
         int healthColor = this.getHealthColor(pct, hudAlpha);
         float blink = 1.0F;
         if (pct < 0.2F) {
            blink = 0.45F + 0.55F * (float)Math.abs(Math.sin((double)System.currentTimeMillis() / 180.0));
         }

         healthColor = ColorUtil.multAlpha(healthColor, blink);
         float inner = 1.5F * s;
         RenderUtil.Render2D.rect(x + inner, y + inner, size - inner * 2.0F, size - inner * 2.0F, healthColor, radius * 0.7F);
         String text = hp == Math.floor(hp) ? String.valueOf((int)hp) : String.format("%.1f", hp);

         Font font = Fonts.sf_bold;
         float textSize = 5.8F * s;
         float textWidth = font.getWidth(text, textSize);
         float textHeight = font.getHeight(textSize);
         float textX = x + (size - textWidth) / 2.0F;
         float textY = y + (size - textHeight) / 2.0F;
         float outline = 0.8F * s;
         int black = ColorUtil.getColor(0, 0, 0, (int)(220.0F * blink));
         int white = ColorUtil.getColor(255, 255, 255, (int)(255.0F * blink));
         font.draw(text, textX - outline, textY, textSize, black);
         font.draw(text, textX + outline, textY, textSize, black);
         font.draw(text, textX, textY - outline, textSize, black);
         font.draw(text, textX, textY + outline, textSize, black);
         font.draw(text, textX - outline, textY - outline, textSize, black);
         font.draw(text, textX + outline, textY - outline, textSize, black);
         font.draw(text, textX - outline, textY + outline, textSize, black);
         font.draw(text, textX + outline, textY + outline, textSize, black);
         font.draw(text, textX, textY, textSize, white);
         dragSetting.size.set(size, size);
      }
   }

   private int getHealthColor(float pct, float hudAlpha) {
      int red = ColorUtil.getColor(255, 75, 75, 255);
      int yellow = ColorUtil.getColor(255, 205, 85, 255);
      int green = ColorUtil.getColor(95, 220, 115, 255);
      int color = pct < 0.5F ? ColorUtil.overCol(red, yellow, pct * 2.0F) : ColorUtil.overCol(yellow, green, (pct - 0.5F) * 2.0F);
      return ColorUtil.replAlpha(color, 0.55F + 0.35F * hudAlpha);
   }
}
