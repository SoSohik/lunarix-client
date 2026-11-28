package ru.mentions.module.impl.misc;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.module.api.Category;
import ru.mentions.module.api.Module;
import ru.mentions.module.api.ModuleInfo;
import ru.mentions.module.api.settings.impl.ModeSetting;
import ru.mentions.utils.math.ChatUtils;
import ru.mentions.utils.other.Instance;

@ModuleInfo(
   name = "ChatTranslate",
   desc = "Автоматический перевод входящих сообщений чата на выбранный язык",
   category = Category.OTHER
)
@Environment(EnvType.CLIENT)
public class ChatTranslate extends Module {
   public final ModeSetting targetLang = new ModeSetting(this, "Язык", "uk", "uk", "ru", "en", "pl", "de");
   private static final HttpClient HTTP = HttpClient.newHttpClient();

   public static ChatTranslate get() {
      return Instance.get(ChatTranslate.class);
   }

   public void translateAsync(String text) {
      if (!this.isEnabled() || text == null || text.isBlank()) {
         return;
      }
      String lang = this.targetLang.getValue();
      new Thread(() -> {
         try {
            String q = URLEncoder.encode(text, StandardCharsets.UTF_8);
            String url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=" + lang + "&dt=t&q=" + q;
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            String body = resp.body();
            int firstQuote = body.indexOf('"');
            int secondQuote = firstQuote != -1 ? body.indexOf('"', firstQuote + 1) : -1;
            if (firstQuote != -1 && secondQuote > firstQuote) {
               String translated = body.substring(firstQuote + 1, secondQuote);
               if (!translated.equalsIgnoreCase(text) && mc.field_1724 != null) {
                  mc.execute(() -> ChatUtils.addChatMessage("§7[TR -> " + lang + "] §f" + translated));
               }
            }
         } catch (Exception ignored) {
         }
      }, "Lunarix-Translate").start();
   }
}
