package ru.mentions.command.impl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import ru.mentions.Client;
import ru.mentions.command.Command;
import ru.mentions.config.MacroManager;
import ru.mentions.utils.math.ChatUtils;

@Environment(EnvType.CLIENT)
public class MacroCommand extends Command {
   public MacroCommand() {
      super("macro", ".macro <add|remove|list|clear>", "Управление макросами");
   }

   @Override
   public void execute(String[] args) {
      if (args.length == 0) {
         this.showHelp();
         return;
      }

      MacroManager manager = Client.get().macroManager();
      if (manager == null) {
         ChatUtils.addChatMessage("§cMacroManager не инициализирован");
         return;
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      switch (sub) {
         case "add" -> {
            if (args.length < 4) {
               ChatUtils.addChatMessage("§7Использование: §f.macro add <название> <клавиша> <команда/текст>");
               return;
            }
            String name = args[1];
            String keyStr = args[2];
            int keyCode = MacroManager.parseKey(keyStr);
            if (keyCode <= 0) {
               ChatUtils.addChatMessage("§cКлавиша §f" + keyStr.toUpperCase(Locale.ROOT) + " §cне найдена");
               return;
            }
            String text = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
            manager.addMacro(name, keyCode, text);
            ChatUtils.addChatMessage("§aМакрос §f" + name + " §aдобавлен на §f" + MacroManager.keyName(keyCode));
         }
         case "remove", "del", "delete" -> {
            if (args.length < 2) {
               ChatUtils.addChatMessage("§7Использование: §f.macro remove <название>");
               return;
            }
            String name = args[1];
            if (manager.removeMacro(name)) {
               ChatUtils.addChatMessage("§aМакрос §f" + name + " §aудалён");
            } else {
               ChatUtils.addChatMessage("§cМакрос §f" + name + " §cне найден");
            }
         }
         case "list" -> {
            List<MacroManager.Macro> macros = manager.getMacros();
            if (macros.isEmpty()) {
               ChatUtils.addChatMessage("§7Список макросов пуст");
               return;
            }
            StringBuilder sb = new StringBuilder("§7Макросы §8[" + macros.size() + "§8]§7:");
            for (MacroManager.Macro macro : macros) {
               sb.append("\n§f")
                  .append(macro.name())
                  .append(" §7[§a")
                  .append(MacroManager.keyName(macro.keyCode()))
                  .append("§7] §r")
                  .append(macro.text());
            }
            ChatUtils.addChatMessage(sb.toString());
         }
         case "clear" -> {
            if (manager.getMacros().isEmpty()) {
               ChatUtils.addChatMessage("§7Список макросов уже пуст");
               return;
            }
            manager.clear();
            ChatUtils.addChatMessage("§aВсе макросы очищены");
         }
         default -> this.showHelp();
      }
   }

   private void showHelp() {
      ChatUtils.addChatMessage("§7Использование: §f.macro add <имя> <клавиша> <текст> §7| §fremove <имя> §7| §flist §7| §fclear");
   }

   @Override
   public List<String> getSuggestions(String subPrefix) {
      String[] parts = subPrefix.split(" ", 3);
      if (parts.length <= 1) {
         String p = parts[0].toLowerCase(Locale.ROOT);
         List<String> out = new ArrayList<>();
         for (String sub : List.of("add", "remove", "list", "clear")) {
            if (sub.startsWith(p)) {
               out.add(sub);
            }
         }
         return out;
      }
      if (parts.length == 2 && parts[0].equalsIgnoreCase("remove")) {
         MacroManager manager = Client.get().macroManager();
         if (manager != null) {
            String p = parts[1].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (MacroManager.Macro macro : manager.getMacros()) {
               if (macro.name().toLowerCase(Locale.ROOT).startsWith(p)) {
                  out.add(macro.name());
               }
            }
            return out;
         }
      }
      return List.of();
   }
}
