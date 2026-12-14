package ru.mentions.command.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_2338;
import net.minecraft.class_2586;
import net.minecraft.class_2680;
import net.minecraft.class_2818;
import net.minecraft.class_310;
import net.minecraft.class_638;
import ru.mentions.command.Command;
import ru.mentions.module.impl.utils.BaseFinder;
import ru.mentions.module.impl.utils.BaseFinderStore;
import ru.mentions.utils.math.ChatUtils;

/**
 * .basefinder / .bf — ручное управление BaseFinder для оператора или AI-агента.
 * Машинный вывод: строки с префиксом BF_JSON: (один валидный JSON на строку).
 */
@Environment(EnvType.CLIENT)
public class BaseFinderCommand extends Command {
   private static final int PAGE_HUMAN = 10;
   private static final int PAGE_JSON = 50;
   private static final int MAX_JSON_CHARS = 12000;
   private static final List<String> SUBS = List.of(
      "status", "scan", "activity", "chunks", "probe", "chunk", "list", "mark", "note", "unmark", "marks", "target",
      "visited", "coverage", "clear", "save", "load", "export", "overlay", "enable", "disable", "help"
   );
   private String pendingClear;
   private long pendingClearAt;

   public BaseFinderCommand() {
      super("basefinder", ".bf <status|scan|list|probe|chunk|activity|chunks|mark|note|marks|unmark|clear|save|load|export|overlay|help>", "Ручной Base Finder");
   }

   private static void msg(String s) {
      ChatUtils.addChatMessage(s);
   }

   private static class_310 mc() {
      return class_310.method_1551();
   }

   @Override
   public void execute(String[] args) {
      BaseFinder bf = BaseFinder.getInstance();
      if (bf == null) {
         msg("§cBaseFinder модуль не найден");
      } else if (args.length == 0) {
         this.help();
      } else {
         try {
            class_310 mc = mc();
            if (mc.field_1687 != null) {
               bf.store().syncContext(mc);
            }

            String sub = args[0].toLowerCase(Locale.ROOT);
            switch (sub) {
               case "status":
                  this.status(bf);
                  break;
               case "scan":
                  this.scan(bf, args);
                  break;
               case "activity":
                  this.activity(bf, args);
                  break;
               case "chunks":
                  this.chunks(bf, args);
                  break;
               case "probe":
                  this.probe(bf, args);
                  break;
               case "chunk":
                  this.chunk(bf, args);
                  break;
               case "list":
                  this.list(bf, args);
                  break;
               case "mark":
                  this.mark(bf, args);
                  break;
               case "note":
                  this.note(bf, args);
                  break;
               case "unmark":
                  this.unmark(bf, args);
                  break;
               case "marks":
                  this.marks(bf, args);
                  break;
               case "target":
                  this.target(bf, args);
                  break;
               case "visited":
               case "coverage":
                  this.coverage(bf, args);
                  break;
               case "clear":
                  this.clear(bf, args);
                  break;
               case "save":
                  if (!bf.store().hasContext()) {
                     msg("§cBaseFinder: нет контекста (зайдите в мир)");
                  } else {
                     bf.store().saveAsync();
                     msg("§aBaseFinder: saved §7→ " + bf.store().currentFile());
                  }
                  break;
               case "load":
                  if (!bf.store().hasContext()) {
                     msg("§cBaseFinder: нет контекста (зайдите в мир)");
                  } else if (bf.store().load()) {
                     msg("§aBaseFinder: loaded §7hits " + bf.store().hitCount() + ", chunks " + bf.store().chunkCount() + ", marks " + bf.store().marks().size());
                  } else {
                     msg("§7BaseFinder: файл не найден или не прочитан: " + bf.store().currentFile());
                  }
                  break;
               case "export":
                  this.export(bf);
                  break;
               case "overlay":
                  this.overlay(bf, args);
                  break;
               case "enable":
                  bf.setEnabled(true);
                  msg("§aBaseFinder enabled §7(автоскана нет — используйте .bf scan)");
                  break;
               case "disable":
                  bf.setEnabled(false);
                  msg("§7BaseFinder disabled");
                  break;
               default:
                  this.help();
            }
         } catch (Throwable t) {
            msg("§cBaseFinder error: §7" + t.getClass().getSimpleName() + (t.getMessage() != null ? ": " + t.getMessage() : ""));
         }
      }
   }

   // ------------------------------------------------------------------ helpers

   private static boolean needWorld() {
      class_310 mc = mc();
      if (mc.field_1687 != null && mc.field_1724 != null) {
         return true;
      } else {
         msg("§cBaseFinder: нужна загруженная игра (мир/игрок)");
         return false;
      }
   }

   private static Integer parseInt(String s) {
      try {
         return Integer.parseInt(s);
      } catch (Exception var2) {
         return null;
      }
   }

   /** Поддержка ~ и ~N относительно позиции игрока. */
   private static Integer coord(String s, double base) {
      if (s == null) {
         return null;
      } else if (s.startsWith("~")) {
         if (s.length() == 1) {
            return (int)Math.floor(base);
         } else {
            Integer off = parseInt(s.substring(1));
            return off == null ? null : (int)Math.floor(base) + off;
         }
      } else {
         try {
            return (int)Math.floor(Double.parseDouble(s));
         } catch (Exception var4) {
            return null;
         }
      }
   }

   private static int dist(int x, int z) {
      class_310 mc = mc();
      if (mc.field_1724 == null) {
         return -1;
      } else {
         double dx = x + 0.5 - mc.field_1724.method_23317();
         double dz = z + 0.5 - mc.field_1724.method_23321();
         return (int)Math.round(Math.sqrt(dx * dx + dz * dz));
      }
   }

   private static String dir(int x, int z) {
      class_310 mc = mc();
      return mc.field_1724 == null ? "" : BaseFinder.direction(x - mc.field_1724.method_23317(), z - mc.field_1724.method_23321());
   }

   private static String json(Object o) {
      return BaseFinderStore.gson().toJson(o);
   }

   /** Печатает массив одной строкой BF_JSON:, урезая хвост до MAX_JSON_CHARS (JSON остаётся валидным). */
   private static void printJsonArray(String tag, List<? extends Object> items) {
      List<Object> list = new ArrayList<>(items);
      String out = json(list);

      while (out.length() > MAX_JSON_CHARS && !list.isEmpty()) {
         list.remove(list.size() - 1);
         out = json(list);
      }

      msg("BF_JSON:" + (tag == null ? "" : tag + ":") + out);
   }

   private static long since(long t) {
      return (System.currentTimeMillis() - t) / 1000L;
   }

   // ------------------------------------------------------------------ status / help

   private void help() {
      msg("§bBaseFinder §7— ручной поиск. Команды (.bf = .basefinder):");
      msg("§f.bf status §8| §f.bf scan [r] [minY] [maxY] §8| §f.bf scan stop §8| §f.bf enable/disable");
      msg("§f.bf list [page] §8| §f.bf list json [page] §8| §f.bf probe <x> <y> <z> §8| §f.bf chunk <cx> <cz>");
      msg("§f.bf activity [sec] [json] §8| §f.bf chunks [r] §8| §f.bf coverage [r]");
      msg("§f.bf mark <name> [x y z] §8| §f.bf note <id> <text> §8| §f.bf unmark <id> §8| §f.bf marks [json|clear] §8| §f.bf target <id|off>");
      msg("§f.bf clear [scan|marks|all] §7(повторить за 5с или + confirm) §8| §f.bf save/load/export §8| §f.bf overlay on|off");
      msg("§7JSON-схема .bf list json: [{chunkX,chunkZ,x,z,dist,storage,chests,barrels,shulkers,enderChests,furnaces,hoppers,dispensers,spawners,redstone,activity,ignored,newChunk,age,ageReason,score,lastScan}]");
   }

   private void status(BaseFinder bf) {
      class_310 mc = mc();
      BaseFinderStore st = bf.store();
      String pos = mc.field_1724 == null
         ? "n/a"
         : mc.field_1724.method_31477() + " " + mc.field_1724.method_31478() + " " + mc.field_1724.method_31479() + " (chunk " + (mc.field_1724.method_31477() >> 4) + ","
            + (mc.field_1724.method_31479() >> 4) + ")";
      msg(
         "§bBaseFinder §7status §8| §7module §f" + (bf.isEnabled() ? "ON" : "OFF") + " §7server §f" + st.server() + " §7dim §f" + st.dimension() + " §7pos §f" + pos
      );
      msg(
         "§7hits §f" + st.hitCount() + " §7chunks §f" + st.chunkCount() + " §7marks §f" + st.marks().size() + " §7scanned §f" + st.scannedCount() + " §7visited §f"
            + st.visitedCount() + " §7activity buf §f" + st.activity().size() + " §7scan §f" + (bf.isScanning() ? bf.scanProgress() + " (queue " + bf.queuedChunks() + ")" : "idle")
      );
      msg(
         "§7layers: storage=" + bf.scanStorage.getValue() + " spawner=" + bf.scanSpawners.getValue() + " redstone=" + bf.scanRedstone.getValue() + " passive="
            + bf.passive.getValue() + " newChunks=" + bf.newChunks.getValue() + " overlay=" + bf.overlay.getValue() + " §7file §f" + st.currentFile()
            + (st.lastIoError() != null ? " §cIO: " + st.lastIoError() : "")
      );
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("enabled", bf.isEnabled());
      m.put("server", st.server());
      m.put("dimension", st.dimension());
      if (mc.field_1724 != null) {
         m.put("x", mc.field_1724.method_31477());
         m.put("y", mc.field_1724.method_31478());
         m.put("z", mc.field_1724.method_31479());
      }

      m.put("hits", st.hitCount());
      m.put("chunks", st.chunkCount());
      m.put("marks", st.marks().size());
      m.put("scanning", bf.isScanning());
      m.put("queue", bf.queuedChunks());
      msg("BF_JSON:status:" + json(m));
   }

   // ------------------------------------------------------------------ scan

   private void scan(BaseFinder bf, String[] args) {
      if (args.length >= 2 && args[1].equalsIgnoreCase("stop")) {
         if (!bf.stopScan()) {
            msg("§7BaseFinder: скан не запущен");
         }
      } else if (needWorld()) {
         Integer r = args.length >= 2 ? parseInt(args[1]) : null;
         Integer y0 = args.length >= 3 ? parseInt(args[2]) : null;
         Integer y1 = args.length >= 4 ? parseInt(args[3]) : null;
         if ((args.length < 2 || r != null) && (args.length < 3 || y0 != null) && (args.length < 4 || y1 != null)) {
            String err = bf.startScan(r, y0, y1);
            if (err != null) {
               msg("§cBaseFinder: " + err);
            }
         } else {
            msg("§7Использование: §f.bf scan [radius 1-32] [minY] [maxY] §7| §f.bf scan stop");
         }
      }
   }

   // ------------------------------------------------------------------ list

   private List<BaseFinderStore.ChunkSummary> sortedChunks(BaseFinder bf) {
      List<BaseFinderStore.ChunkSummary> list = new ArrayList<>();

      for (BaseFinderStore.ChunkSummary s : bf.store().chunks()) {
         if (!s.isEmpty()) {
            list.add(s);
         }
      }

      list.sort((a, b) -> {
         int c = Double.compare(b.score, a.score);
         return c != 0 ? c : Integer.compare(dist(a.centerX(), a.centerZ()), dist(b.centerX(), b.centerZ()));
      });
      return list;
   }

   private Map<String, Object> chunkJson(BaseFinder bf, BaseFinderStore.ChunkSummary s, long activitySince) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("chunkX", s.chunkX);
      m.put("chunkZ", s.chunkZ);
      m.put("x", s.centerX());
      m.put("z", s.centerZ());
      m.put("dist", dist(s.centerX(), s.centerZ()));
      m.put("storage", s.storage());
      m.put("chests", s.chests);
      m.put("barrels", s.barrels);
      m.put("shulkers", s.shulkers);
      m.put("enderChests", s.enderChests);
      m.put("furnaces", s.furnaces);
      m.put("hoppers", s.hoppers);
      m.put("dispensers", s.dispensers);
      m.put("spawners", s.spawners);
      m.put("redstone", s.redstone);
      m.put("activity", bf.store().activityInChunk(s.chunkX, s.chunkZ, activitySince));
      m.put("ignored", s.ignored);
      m.put("newChunk", s.age == BaseFinderStore.ChunkAge.NEW);
      m.put("age", s.age == null ? "UNKNOWN" : s.age.name());
      m.put("ageReason", s.ageReason);
      m.put("score", s.score);
      m.put("lastScan", s.lastScan);
      return m;
   }

   private void list(BaseFinder bf, String[] args) {
      boolean asJson = args.length >= 2 && args[1].equalsIgnoreCase("json");
      Integer pageArg = parseInt(args.length >= (asJson ? 3 : 2) ? args[asJson ? 2 : 1] : "1");
      int page = Math.max(1, pageArg == null ? 1 : pageArg);
      List<BaseFinderStore.ChunkSummary> all = this.sortedChunks(bf);
      int per = asJson ? PAGE_JSON : PAGE_HUMAN;
      int from = (page - 1) * per;
      int to = Math.min(all.size(), from + per);
      long activitySince = System.currentTimeMillis() - 300000L;
      if (asJson) {
         List<Map<String, Object>> out = new ArrayList<>();

         for (int i = from; i < to; i++) {
            out.add(this.chunkJson(bf, all.get(i), activitySince));
         }

         printJsonArray(null, out);
      } else if (all.isEmpty()) {
         msg("§7BaseFinder: нет данных. Сначала §f.bf scan");
      } else {
         int pages = (all.size() + per - 1) / per;
         int need = bf.minStorage.getValue().intValue();
         msg("§bBaseFinder §7list §f" + page + "/" + pages + " §7(" + all.size() + " chunks, sort by score; score — лишь счётчик, не вывод)");

         for (int i = from; i < to; i++) {
            BaseFinderStore.ChunkSummary s = all.get(i);
            int act = bf.store().activityInChunk(s.chunkX, s.chunkZ, activitySince);
            msg(
               (s.storage() >= need ? "§6★ " : "§7  ") + "§e[" + s.chunkX + "," + s.chunkZ + "] §7(" + s.centerX() + "," + s.centerZ() + ") §f" + dist(s.centerX(), s.centerZ())
                  + "m " + dir(s.centerX(), s.centerZ()) + " §7storage=§f" + s.storage() + " §8(c" + s.chests + " b" + s.barrels + " s" + s.shulkers + " e" + s.enderChests
                  + " f" + s.furnaces + " h" + s.hoppers + " d" + s.dispensers + ") §7redstone=§f" + s.redstone + " §7spawner=§f" + s.spawners + " §7act=§f" + act
                  + " §7age=§f" + s.age + " §7score=§f" + s.score
            );
         }
      }
   }

   // ------------------------------------------------------------------ probe / chunk

   private void probe(BaseFinder bf, String[] args) {
      if (needWorld()) {
         class_310 mc = mc();
         if (args.length < 4) {
            msg("§7Использование: §f.bf probe <x> <y> <z> §7(поддерживается ~)");
         } else {
            Integer x = coord(args[1], mc.field_1724.method_23317());
            Integer y = coord(args[2], mc.field_1724.method_23318());
            Integer z = coord(args[3], mc.field_1724.method_23321());
            if (x != null && y != null && z != null) {
               class_638 world = mc.field_1687;
               int cx = x >> 4;
               int cz = z >> 4;
               boolean loaded = world.method_8393(cx, cz);
               msg("§bBaseFinder §7probe §f" + x + " " + y + " " + z + " §7chunk §f" + cx + "," + cz + " §7dist §f" + dist(x, z) + "m " + dir(x, z) + " §7loaded §f" + loaded);
               Map<String, Object> j = new LinkedHashMap<>();
               j.put("x", x);
               j.put("y", y);
               j.put("z", z);
               j.put("chunkX", cx);
               j.put("chunkZ", cz);
               j.put("loaded", loaded);
               if (loaded) {
                  class_2338 pos = new class_2338(x, y, z);
                  class_2680 state = world.method_8320(pos);
                  String block = state == null ? "null" : BaseFinder.blockId(state.method_26204());
                  class_2586 be = world.method_8321(pos);
                  String beKind = be == null ? "none" : BaseFinder.storageKindName(BaseFinder.storageKind(be));
                  msg("§7block §f" + block + " §7blockEntity §f" + (be == null ? "none" : be.getClass().getSimpleName() + "/" + beKind));
                  j.put("block", block);
                  j.put("blockEntity", be == null ? null : beKind);
                  Map<String, Integer> near = new HashMap<>();
                  int nearCount = 0;

                  for (int dx = -1; dx <= 1; dx++) {
                     for (int dz = -1; dz <= 1; dz++) {
                        if (world.method_8393(cx + dx, cz + dz)) {
                           class_2818 ch = world.method_8497(cx + dx, cz + dz);
                           if (ch != null) {
                              for (class_2586 e : new ArrayList<>(ch.method_12214().values())) {
                                 class_2338 p = e == null ? null : e.method_11016();
                                 if (p != null && Math.abs(p.method_10263() - x) <= 8 && Math.abs(p.method_10264() - y) <= 8 && Math.abs(p.method_10260() - z) <= 8) {
                                    class_2680 bs = e.method_11010();
                                    near.merge(bs == null ? "unknown" : BaseFinder.blockId(bs.method_26204()), 1, Integer::sum);
                                    nearCount++;
                                 }
                              }
                           }
                        }
                     }
                  }

                  msg("§7block entities ±8: §f" + nearCount + (near.isEmpty() ? "" : " §8" + near));
                  j.put("nearBlockEntities", near);
               }

               List<String> hitsNear = new ArrayList<>();

               for (int dx = -1; dx <= 1; dx++) {
                  for (int dz = -1; dz <= 1; dz++) {
                     java.util.Iterator<BaseFinderStore.Hit> it = bf.store().hitsInChunk(cx + dx, cz + dz);

                     while (it.hasNext()) {
                        BaseFinderStore.Hit h = it.next();
                        if (Math.abs(h.x - x) <= 8 && Math.abs(h.y - y) <= 8 && Math.abs(h.z - z) <= 8 && hitsNear.size() < 20) {
                           hitsNear.add(h.type + ":" + h.blockId + "@" + h.x + "," + h.y + "," + h.z);
                        }
                     }
                  }
               }

               msg("§7known hits ±8: §f" + hitsNear.size() + (hitsNear.isEmpty() ? "" : " §8" + String.join(" ", hitsNear)));
               j.put("hitsNear", hitsNear);
               long since = System.currentTimeMillis() - 300000L;
               int act = 0;
               long last = 0L;

               for (BaseFinderStore.Activity a : bf.store().activity()) {
                  if (a.time >= since && Math.abs(a.x - x) <= 16 && Math.abs(a.y - y) <= 16 && Math.abs(a.z - z) <= 16) {
                     act++;
                     last = Math.max(last, a.time);
                  }
               }

               msg("§7activity ±16 (5 min): §f" + act + (last > 0L ? " §7last §f" + since(last) + "s ago" : "") + (bf.passive.getValue() ? "" : " §8(passive layer off)"));
               j.put("activity5m", act);
               BaseFinderStore.ChunkSummary s = bf.store().getChunk(cx, cz);
               String age = s == null ? "UNKNOWN" : s.age.name();
               msg("§7chunk summary: §f" + (s == null ? "none" : "storage=" + s.storage() + " redstone=" + s.redstone + " spawner=" + s.spawners + " age=" + age + " score=" + s.score));
               j.put("age", age);
               List<String> marksNear = new ArrayList<>();

               for (BaseFinderStore.Mark mk : bf.store().marks()) {
                  if (Math.abs(mk.x - x) <= 32 && Math.abs(mk.z - z) <= 32) {
                     marksNear.add("#" + mk.id + " " + mk.name);
                  }
               }

               if (!marksNear.isEmpty()) {
                  msg("§7marks ±32: §a" + String.join(", ", marksNear));
               }

               j.put("marksNear", marksNear);
               msg("BF_JSON:probe:" + json(j));
            } else {
               msg("§cBaseFinder: неверные координаты");
            }
         }
      }
   }

   private void chunk(BaseFinder bf, String[] args) {
      if (needWorld()) {
         class_310 mc = mc();
         Integer cx;
         Integer cz;
         if (args.length >= 3) {
            cx = parseInt(args[1]);
            cz = parseInt(args[2]);
         } else {
            cx = mc.field_1724.method_31477() >> 4;
            cz = mc.field_1724.method_31479() >> 4;
         }

         if (cx != null && cz != null) {
            Map<String, Integer> blocks = new HashMap<>();
            BaseFinderStore.ChunkSummary s = bf.scanChunk(
               mc.field_1687,
               cx,
               cz,
               bf.minY.getValue().intValue(),
               bf.maxY.getValue().intValue(),
               bf.scanStorage.getValue(),
               bf.scanSpawners.getValue(),
               bf.scanRedstone.getValue(),
               new BaseFinder.ScanCounter(bf.scanHitLimit.getValue().intValue()),
               blocks
            );
            if (s == null) {
               BaseFinderStore.ChunkSummary old = bf.store().getChunk(cx, cz);
               msg("§7BaseFinder: чанк §f" + cx + "," + cz + " §7не загружен" + (old == null ? "" : " §8(сохранено: storage=" + old.storage() + " redstone=" + old.redstone + " age=" + old.age + ")"));
            } else {
               int act = bf.store().activityInChunk(cx, cz, System.currentTimeMillis() - 300000L);
               msg(
                  "§bBaseFinder §7chunk §e[" + cx + "," + cz + "] §7(" + s.centerX() + "," + s.centerZ() + ") §f" + dist(s.centerX(), s.centerZ()) + "m §7storage=§f" + s.storage()
                     + " §8(c" + s.chests + " b" + s.barrels + " s" + s.shulkers + " e" + s.enderChests + " f" + s.furnaces + " h" + s.hoppers + " d" + s.dispensers
                     + ") §7redstone=§f" + s.redstone + " §7spawner=§f" + s.spawners + " §7ignored=§f" + s.ignored + " §7act5m=§f" + act + " §7age=§f" + s.age
                     + (s.ageReason != null ? " §8(" + s.ageReason + ")" : "")
               );
               String top = blocks.entrySet()
                  .stream()
                  .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                  .limit(12)
                  .map(e -> e.getKey().replace("minecraft:", "") + "×" + e.getValue())
                  .collect(Collectors.joining(" "));
               if (!top.isEmpty()) {
                  msg("§7blocks: §f" + top);
               }

               Map<String, Object> j = this.chunkJson(bf, s, System.currentTimeMillis() - 300000L);
               j.put("blocks", blocks);
               msg("BF_JSON:chunk:" + json(j));
               bf.persistSoon();
            }
         } else {
            msg("§7Использование: §f.bf chunk <cx> <cz>");
         }
      }
   }

   // ------------------------------------------------------------------ activity / chunks / coverage

   private void activity(BaseFinder bf, String[] args) {
      if (needWorld()) {
         class_310 mc = mc();
         boolean asJson = false;
         int seconds = 60;

         for (int i = 1; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("json")) {
               asJson = true;
            } else {
               Integer v = parseInt(args[i]);
               if (v != null) {
                  seconds = Math.max(1, Math.min(1800, v));
               }
            }
         }

         int radiusBlocks = bf.radius.getValue().intValue() * 16 + 8;
         long since = System.currentTimeMillis() - seconds * 1000L;
         double px = mc.field_1724.method_23317();
         double pz = mc.field_1724.method_23321();
         Map<Long, List<BaseFinderStore.Activity>> byChunk = new LinkedHashMap<>();
         int total = 0;

         for (BaseFinderStore.Activity a : bf.store().activity()) {
            if (a.time >= since && Math.abs(a.x - px) <= radiusBlocks && Math.abs(a.z - pz) <= radiusBlocks) {
               byChunk.computeIfAbsent(BaseFinderStore.chunkKey(a.x >> 4, a.z >> 4), k -> new ArrayList<>()).add(a);
               total++;
            }
         }

         List<Map.Entry<Long, List<BaseFinderStore.Activity>>> groups = new ArrayList<>(byChunk.entrySet());
         groups.sort((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()));
         if (asJson) {
            List<Map<String, Object>> out = new ArrayList<>();

            for (Map.Entry<Long, List<BaseFinderStore.Activity>> g : groups) {
               List<BaseFinderStore.Activity> l = g.getValue();
               BaseFinderStore.Activity last = l.get(l.size() - 1);
               Map<String, Object> m = new LinkedHashMap<>();
               m.put("chunkX", BaseFinderStore.keyChunkX(g.getKey()));
               m.put("chunkZ", BaseFinderStore.keyChunkZ(g.getKey()));
               m.put("events", l.size());
               m.put("lastX", last.x);
               m.put("lastY", last.y);
               m.put("lastZ", last.z);
               m.put("lastBlock", last.blockId);
               m.put("lastAgoSec", since(last.time));
               m.put("dist", dist(last.x, last.z));
               out.add(m);
               if (out.size() >= PAGE_JSON) {
                  break;
               }
            }

            printJsonArray("activity", out);
         } else {
            msg("§bBaseFinder §7activity §f" + seconds + "s §7radius §f" + radiusBlocks + " §7events §f" + total + " §7in §f" + groups.size() + " chunks"
               + (bf.passive.getValue() ? "" : " §c(слой 'Пассивные обновления' выключен)"));

            for (int i = 0; i < Math.min(10, groups.size()); i++) {
               Map.Entry<Long, List<BaseFinderStore.Activity>> g = groups.get(i);
               BaseFinderStore.Activity last = g.getValue().get(g.getValue().size() - 1);
               msg("§9[" + BaseFinderStore.keyChunkX(g.getKey()) + "," + BaseFinderStore.keyChunkZ(g.getKey()) + "] §fn=" + g.getValue().size() + " §7last §f" + last.x + " " + last.y + " "
                  + last.z + " §7" + last.blockId.replace("minecraft:", "") + " §8" + since(last.time) + "s ago, " + dist(last.x, last.z) + "m");
            }
         }
      }
   }

   private void chunks(BaseFinder bf, String[] args) {
      if (needWorld()) {
         class_310 mc = mc();
         Integer rArg = args.length >= 2 ? parseInt(args[1]) : null;
         int r = Math.max(1, Math.min(32, rArg == null ? 8 : rArg));
         int pcx = mc.field_1724.method_31477() >> 4;
         int pcz = mc.field_1724.method_31479() >> 4;
         int nNew = 0;
         int nOld = 0;
         int nUnknown = 0;
         List<String> newList = new ArrayList<>();
         StringBuilder map = new StringBuilder();

         for (int dz = -r; dz <= r; dz++) {
            StringBuilder row = new StringBuilder();

            for (int dx = -r; dx <= r; dx++) {
               BaseFinderStore.ChunkSummary s = bf.store().getChunk(pcx + dx, pcz + dz);
               BaseFinderStore.ChunkAge age = s == null ? BaseFinderStore.ChunkAge.UNKNOWN : s.age;
               if (age == BaseFinderStore.ChunkAge.NEW) {
                  nNew++;
                  if (newList.size() < 20) {
                     newList.add((pcx + dx) + "," + (pcz + dz));
                  }
               } else if (age == BaseFinderStore.ChunkAge.OLD) {
                  nOld++;
               } else {
                  nUnknown++;
               }

               if (r <= 8) {
                  row.append(dx == 0 && dz == 0 ? "§f@" : age == BaseFinderStore.ChunkAge.NEW ? "§aN" : age == BaseFinderStore.ChunkAge.OLD ? "§7O" : "§8·");
               }
            }

            if (r <= 8) {
               map.append(row).append('\n');
            }
         }

         msg("§bBaseFinder §7chunks r=" + r + " §aNEW " + nNew + " §7OLD " + nOld + " §8UNKNOWN " + nUnknown + (bf.newChunks.getValue() ? "" : " §c(слой 'Новые чанки' выключен)")
            + " §8— подсказка для глаз, не вывод");
         if (r <= 8) {
            for (String line : map.toString().split("\n")) {
               msg(line);
            }
         } else if (!newList.isEmpty()) {
            msg("§7NEW: §a" + String.join(" ", newList));
         }
      }
   }

   private void coverage(BaseFinder bf, String[] args) {
      if (needWorld()) {
         class_310 mc = mc();
         Integer rArg = args.length >= 2 ? parseInt(args[1]) : null;
         int r = Math.max(1, Math.min(16, rArg == null ? 8 : rArg));
         int pcx = mc.field_1724.method_31477() >> 4;
         int pcz = mc.field_1724.method_31479() >> 4;
         int scanned = 0;
         int visited = 0;
         msg("§bBaseFinder §7coverage r=" + r + " §8(§bS§8 scanned, §eV§8 visited, §6#§8 storage≥min, §f@§8 you; north up)");
         int need = bf.minStorage.getValue().intValue();

         for (int dz = -r; dz <= r; dz++) {
            StringBuilder row = new StringBuilder();

            for (int dx = -r; dx <= r; dx++) {
               int cx = pcx + dx;
               int cz = pcz + dz;
               BaseFinderStore.ChunkSummary s = bf.store().getChunk(cx, cz);
               boolean sc = bf.store().isScanned(cx, cz);
               boolean vi = bf.store().isVisited(cx, cz);
               if (sc) {
                  scanned++;
               }

               if (vi) {
                  visited++;
               }

               if (dx == 0 && dz == 0) {
                  row.append("§f@");
               } else if (s != null && s.storage() >= need) {
                  row.append("§6#");
               } else if (sc) {
                  row.append("§bS");
               } else if (vi) {
                  row.append("§eV");
               } else {
                  row.append("§8·");
               }
            }

            msg(row.toString());
         }

         msg("§7scanned §f" + scanned + " §7visited §f" + visited + " §7of §f" + (2 * r + 1) * (2 * r + 1) + " §7chunks; total scanned §f" + bf.store().scannedCount());
      }
   }

   // ------------------------------------------------------------------ marks

   private void mark(BaseFinder bf, String[] args) {
      if (args.length < 2) {
         msg("§7Использование: §f.bf mark <name> [x y z]");
      } else if (bf.store().hasContext() || needWorld()) {
         class_310 mc = mc();
         String name = args[1].length() > 48 ? args[1].substring(0, 48) : args[1];
         Integer x;
         Integer y;
         Integer z;
         if (args.length >= 5) {
            double bx = mc.field_1724 != null ? mc.field_1724.method_23317() : 0.0;
            double by = mc.field_1724 != null ? mc.field_1724.method_23318() : 0.0;
            double bz = mc.field_1724 != null ? mc.field_1724.method_23321() : 0.0;
            x = coord(args[2], bx);
            y = coord(args[3], by);
            z = coord(args[4], bz);
         } else {
            if (mc.field_1724 == null) {
               msg("§cBaseFinder: нет игрока — укажите координаты");
               return;
            }

            x = mc.field_1724.method_31477();
            y = mc.field_1724.method_31478();
            z = mc.field_1724.method_31479();
         }

         if (x != null && y != null && z != null) {
            if (bf.store().marks().size() >= BaseFinder.MARK_LIMIT) {
               msg("§cBaseFinder: достигнут лимит меток (" + BaseFinder.MARK_LIMIT + ")");
            } else {
               BaseFinderStore.Mark m = bf.store().addMark(name, x, y, z);
               msg("§aBaseFinder mark §f#" + m.id + " " + m.name + " §7at §f" + x + " " + y + " " + z + " §7(" + dist(x, z) + "m)");
               msg("BF_JSON:mark:" + json(this.markJson(m)));
               bf.persistSoon();
            }
         } else {
            msg("§cBaseFinder: неверные координаты");
         }
      }
   }

   private Map<String, Object> markJson(BaseFinderStore.Mark m) {
      Map<String, Object> j = new LinkedHashMap<>();
      j.put("id", m.id);
      j.put("name", m.name);
      j.put("x", m.x);
      j.put("y", m.y);
      j.put("z", m.z);
      j.put("note", m.note);
      j.put("dist", dist(m.x, m.z));
      j.put("createdAt", m.createdAt);
      return j;
   }

   private void note(BaseFinder bf, String[] args) {
      if (args.length < 3) {
         msg("§7Использование: §f.bf note <id> <text>");
      } else {
         BaseFinderStore.Mark m = bf.store().findMark(args[1]);
         if (m == null) {
            msg("§cBaseFinder: метка §f" + args[1] + "§c не найдена");
         } else {
            String text = String.join(" ", java.util.Arrays.copyOfRange(args, 2, args.length));
            m.note = text.length() > 256 ? text.substring(0, 256) : text;
            bf.store().markDirty();
            bf.persistSoon();
            msg("§aBaseFinder note §f#" + m.id + " §7→ §f" + m.note);
         }
      }
   }

   private void unmark(BaseFinder bf, String[] args) {
      if (args.length < 2) {
         msg("§7Использование: §f.bf unmark <id>");
      } else {
         BaseFinderStore.Mark m = bf.store().findMark(args[1]);
         if (m != null && bf.store().removeMark(m)) {
            if (bf.getTarget() == m.id) {
               bf.setTarget(-1);
            }

            bf.persistSoon();
            msg("§7BaseFinder: метка §f#" + m.id + " " + m.name + "§7 удалена");
         } else {
            msg("§cBaseFinder: метка §f" + args[1] + "§c не найдена");
         }
      }
   }

   private void marks(BaseFinder bf, String[] args) {
      if (args.length >= 2 && args[1].equalsIgnoreCase("clear")) {
         this.clear(bf, new String[]{"clear", "marks", args.length >= 3 ? args[2] : ""});
      } else {
         List<BaseFinderStore.Mark> list = new ArrayList<>(bf.store().marks());
         list.sort((a, b) -> Integer.compare(dist(a.x, a.z), dist(b.x, b.z)));
         if (args.length >= 2 && args[1].equalsIgnoreCase("json")) {
            List<Map<String, Object>> out = new ArrayList<>();

            for (BaseFinderStore.Mark m : list) {
               out.add(this.markJson(m));
               if (out.size() >= PAGE_JSON) {
                  break;
               }
            }

            printJsonArray("marks", out);
         } else if (list.isEmpty()) {
            msg("§7BaseFinder: меток нет. §f.bf mark <name> [x y z]");
         } else {
            msg("§bBaseFinder §7marks §f" + list.size() + " §8(" + bf.store().server() + "/" + bf.store().dimension() + ")");

            for (int i = 0; i < Math.min(20, list.size()); i++) {
               BaseFinderStore.Mark m = list.get(i);
               msg("§a#" + m.id + " " + m.name + " §f" + m.x + " " + m.y + " " + m.z + " §7" + dist(m.x, m.z) + "m " + dir(m.x, m.z)
                  + (m.note != null && !m.note.isEmpty() ? " §8— " + m.note : ""));
            }
         }
      }
   }

   private void target(BaseFinder bf, String[] args) {
      if (args.length >= 2 && !args[1].equalsIgnoreCase("off")) {
         BaseFinderStore.Mark m = bf.store().findMark(args[1]);
         if (m == null) {
            msg("§cBaseFinder: метка §f" + args[1] + "§c не найдена");
         } else {
            bf.setTarget(m.id);
            msg("§aBaseFinder target §f#" + m.id + " " + m.name + (bf.tracer.getValue() ? "" : " §7(включите настройку 'Трейсер' для линии)"));
         }
      } else {
         bf.setTarget(-1);
         msg("§7BaseFinder: target off");
      }
   }

   // ------------------------------------------------------------------ clear / export / overlay

   private void clear(BaseFinder bf, String[] args) {
      String what = "scan";
      boolean confirm = false;

      for (int i = 1; i < args.length; i++) {
         String a = args[i].toLowerCase(Locale.ROOT);
         if (a.equals("confirm")) {
            confirm = true;
         } else if (a.equals("scan") || a.equals("marks") || a.equals("all")) {
            what = a;
         }
      }

      long now = System.currentTimeMillis();
      boolean repeated = what.equals(this.pendingClear) && now - this.pendingClearAt <= 5000L;
      if (!repeated && !(confirm && what.equals(this.pendingClear) && now - this.pendingClearAt <= 5000L)) {
         this.pendingClear = what;
         this.pendingClearAt = now;
         msg("§eBaseFinder: очистить §f" + what + "§e? Повторите §f.bf clear " + what + "§e (или §f.bf clear " + what + " confirm§e) в течение 5 секунд");
      } else {
         this.pendingClear = null;
         if (bf.isScanning()) {
            bf.stopScan();
         }

         if (what.equals("scan") || what.equals("all")) {
            bf.store().clearScanData();
         }

         if (what.equals("marks") || what.equals("all")) {
            bf.store().clearMarks();
            bf.setTarget(-1);
         }

         bf.persistSoon();
         msg("§aBaseFinder: cleared §f" + what);
      }
   }

   private void export(BaseFinder bf) {
      class_310 mc = mc();
      int px = mc.field_1724 == null ? 0 : mc.field_1724.method_31477();
      int pz = mc.field_1724 == null ? 0 : mc.field_1724.method_31479();
      final BaseFinderStore st = bf.store();
      java.nio.file.Path file = st.exportCsvAsync(px, pz, () -> {
         String err = st.lastIoError();
         msg(err == null ? "§aBaseFinder: export done" : "§cBaseFinder export error: " + err);
      });
      if (file == null) {
         msg("§cBaseFinder: нет контекста (зайдите в мир)");
      } else {
         st.saveAsync();
         msg("§7BaseFinder: exporting CSV → §f" + file);
      }
   }

   private void overlay(BaseFinder bf, String[] args) {
      if (args.length >= 2 && (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
         bf.overlay.set(args[1].equalsIgnoreCase("on"));
         msg("§7BaseFinder overlay §f" + (bf.overlay.getValue() ? "ON" : "OFF"));
      } else {
         msg("§7Использование: §f.bf overlay on|off §7(сейчас " + (bf.overlay.getValue() ? "ON" : "OFF") + ")");
      }
   }

   @Override
   public List<String> getSuggestions(String subPrefix) {
      String[] parts = subPrefix.split(" ", -1);
      if (parts.length <= 1) {
         String p = parts.length == 0 ? "" : parts[0].toLowerCase(Locale.ROOT);
         return SUBS.stream().filter(s -> s.startsWith(p)).collect(Collectors.toList());
      } else {
         String sub = parts[0].toLowerCase(Locale.ROOT);
         String p = parts[parts.length - 1].toLowerCase(Locale.ROOT);
         List<String> opts;
         switch (sub) {
            case "scan":
               opts = parts.length == 2 ? List.of("stop", "4", "8", "16") : List.of();
               break;
            case "list":
               opts = parts.length == 2 ? List.of("json", "1", "2") : List.of();
               break;
            case "marks":
               opts = parts.length == 2 ? List.of("json", "clear") : List.of();
               break;
            case "clear":
               opts = List.of("scan", "marks", "all", "confirm");
               break;
            case "overlay":
               opts = parts.length == 2 ? List.of("on", "off") : List.of();
               break;
            case "activity":
               opts = List.of("30", "60", "300", "json");
               break;
            case "target":
               opts = parts.length == 2 ? List.of("off") : List.of();
               break;
            default:
               opts = List.of();
         }

         String head = String.join(" ", java.util.Arrays.copyOf(parts, parts.length - 1));
         return opts.stream().filter(s -> s.startsWith(p)).map(s -> head + " " + s).collect(Collectors.toList());
      }
   }
}
