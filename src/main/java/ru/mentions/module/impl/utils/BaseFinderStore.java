package ru.mentions.module.impl.utils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.class_310;
import net.minecraft.class_642;
import ru.mentions.utils.math.ChatUtils;

/**
 * Хранилище фактов BaseFinder: хиты, сводки по чанкам, ручные метки, покрытие, буфер активности.
 * Все методы, кроме фоновой записи на диск, вызываются только из главного потока клиента.
 * Никаких выводов «это база» здесь нет — только данные.
 */
@Environment(EnvType.CLIENT)
public final class BaseFinderStore {
   public static final int FORMAT_VERSION = 1;
   private static final Path PRIMARY_ROOT = Path.of("C:/lunarix/client1_21_11/config").resolve("basefinder");
   private static final Path FALLBACK_ROOT = Path.of("basefinder");
   private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
   private static final BaseFinderStore INSTANCE = new BaseFinderStore();
   private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Lunarix-BaseFinder-IO");
      t.setDaemon(true);
      return t;
   });
   private static final long SAVE_DEBOUNCE_MS = 3000L;
   public static final int MAX_ACTIVITY = 1000;
   public static final int MAX_VISITED = 20000;

   private final Long2ObjectOpenHashMap<Hit> hits = new Long2ObjectOpenHashMap<>();
   private final Long2ObjectOpenHashMap<LongOpenHashSet> hitsByChunk = new Long2ObjectOpenHashMap<>();
   private final Long2ObjectOpenHashMap<ChunkSummary> chunks = new Long2ObjectOpenHashMap<>();
   private final List<Mark> marks = new ArrayList<>();
   private final LongOpenHashSet visited = new LongOpenHashSet();
   private final LongOpenHashSet scanned = new LongOpenHashSet();
   private final ArrayDeque<Activity> activity = new ArrayDeque<>();
   private int nextMarkId = 1;
   private String server;
   private String dimension;
   private boolean dirty;
   private long dirtySince;
   private Path root;
   private volatile String lastIoError;
   private volatile long lastSavedAt;

   private BaseFinderStore() {
   }

   public static BaseFinderStore get() {
      return INSTANCE;
   }

   // ---------------------------------------------------------------- model

   @Environment(EnvType.CLIENT)
   public enum HitType {
      STORAGE,
      REDSTONE,
      SPAWNER,
      ACTIVITY,
      NEW_CHUNK,
      MARK;
   }

   @Environment(EnvType.CLIENT)
   public enum ChunkAge {
      NEW,
      OLD,
      UNKNOWN;
   }

   @Environment(EnvType.CLIENT)
   public static final class Hit {
      public int x;
      public int y;
      public int z;
      public HitType type;
      public String blockId;
      public long firstSeen;
      public long lastSeen;
      public int weight;

      public Hit() {
      }

      Hit copy() {
         Hit h = new Hit();
         h.x = this.x;
         h.y = this.y;
         h.z = this.z;
         h.type = this.type;
         h.blockId = this.blockId;
         h.firstSeen = this.firstSeen;
         h.lastSeen = this.lastSeen;
         h.weight = this.weight;
         return h;
      }

      public long packedPos() {
         return packPos(this.x, this.y, this.z);
      }
   }

   @Environment(EnvType.CLIENT)
   public static final class ChunkSummary {
      public int chunkX;
      public int chunkZ;
      public int chests;
      public int barrels;
      public int shulkers;
      public int enderChests;
      public int furnaces;
      public int hoppers;
      public int dispensers;
      public int spawners;
      public int redstone;
      public int ignored;
      public ChunkAge age = ChunkAge.UNKNOWN;
      public String ageReason;
      public double score;
      public long lastScan;

      public ChunkSummary() {
      }

      public int storage() {
         return this.chests + this.barrels + this.shulkers + this.enderChests + this.furnaces + this.hoppers + this.dispensers;
      }

      public void resetCounts() {
         this.chests = this.barrels = this.shulkers = this.enderChests = 0;
         this.furnaces = this.hoppers = this.dispensers = this.spawners = this.redstone = this.ignored = 0;
         this.score = 0.0;
      }

      /**
       * Ваговий лічильник лише для сортування (НЕ висновок "це база"):
       * chests/barrels/hoppers = 1, shulkers = 3, enderChests/furnaces/dispensers = 0.5,
       * spawners = 0.5, redstone = 0.25.
       */
      public void recomputeScore() {
         double s = this.chests + this.barrels + this.hoppers + this.shulkers * 3.0
            + (this.enderChests + this.furnaces + this.dispensers) * 0.5 + this.spawners * 0.5 + this.redstone * 0.25;
         this.score = Math.round(s * 100.0) / 100.0;
      }

      public boolean isEmpty() {
         return this.storage() == 0 && this.spawners == 0 && this.redstone == 0 && this.age == ChunkAge.UNKNOWN;
      }

      public int centerX() {
         return (this.chunkX << 4) + 8;
      }

      public int centerZ() {
         return (this.chunkZ << 4) + 8;
      }

      ChunkSummary copy() {
         ChunkSummary c = new ChunkSummary();
         c.chunkX = this.chunkX;
         c.chunkZ = this.chunkZ;
         c.chests = this.chests;
         c.barrels = this.barrels;
         c.shulkers = this.shulkers;
         c.enderChests = this.enderChests;
         c.furnaces = this.furnaces;
         c.hoppers = this.hoppers;
         c.dispensers = this.dispensers;
         c.spawners = this.spawners;
         c.redstone = this.redstone;
         c.ignored = this.ignored;
         c.age = this.age;
         c.ageReason = this.ageReason;
         c.score = this.score;
         c.lastScan = this.lastScan;
         return c;
      }
   }

   @Environment(EnvType.CLIENT)
   public static final class Mark {
      public int id;
      public String name;
      public int x;
      public int y;
      public int z;
      public String dimension;
      public String server;
      public String note;
      public long createdAt;

      public Mark() {
      }

      Mark copy() {
         Mark m = new Mark();
         m.id = this.id;
         m.name = this.name;
         m.x = this.x;
         m.y = this.y;
         m.z = this.z;
         m.dimension = this.dimension;
         m.server = this.server;
         m.note = this.note;
         m.createdAt = this.createdAt;
         return m;
      }
   }

   /** Событие из пакета (block update). Только в памяти, не сохраняется. */
   @Environment(EnvType.CLIENT)
   public static final class Activity {
      public final int x;
      public final int y;
      public final int z;
      public final String blockId;
      public final long time;

      public Activity(int x, int y, int z, String blockId, long time) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.blockId = blockId;
         this.time = time;
      }
   }

   @Environment(EnvType.CLIENT)
   static final class SaveFile {
      int version = FORMAT_VERSION;
      String server;
      String dimension;
      long updatedAt;
      int nextMarkId;
      List<Hit> hits;
      List<ChunkSummary> chunks;
      List<Mark> marks;
      long[] visited;
      long[] scanned;
   }

   // ---------------------------------------------------------------- keys

   public static long packPos(int x, int y, int z) {
      return ((long)(x & 67108863) << 38) | ((long)(z & 67108863) << 12) | (long)(y & 4095);
   }

   public static int unpackX(long p) {
      return (int)(p >> 38);
   }

   public static int unpackZ(long p) {
      return (int)(p << 26 >> 38);
   }

   public static int unpackY(long p) {
      return (int)(p << 52 >> 52);
   }

   public static long chunkKey(int cx, int cz) {
      return (long)cx & 4294967295L | ((long)cz & 4294967295L) << 32;
   }

   public static int keyChunkX(long key) {
      return (int)key;
   }

   public static int keyChunkZ(long key) {
      return (int)(key >>> 32);
   }

   public static String sanitize(String raw) {
      if (raw == null || raw.isBlank()) {
         return "unknown";
      } else {
         String s = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-zA-Z0-9._-]", "_");
         if (s.length() > 80) {
            s = s.substring(0, 80);
         }

         return s;
      }
   }

   public static String serverKey(class_310 mc) {
      if (mc == null) {
         return null;
      } else {
         try {
            if (mc.method_1542()) {
               return "singleplayer";
            }

            class_642 entry = mc.method_1558();
            if (entry != null && entry.field_3761 != null && !entry.field_3761.isBlank()) {
               return sanitize(entry.field_3761);
            }
         } catch (Throwable var2) {
         }

         return "unknown_server";
      }
   }

   public static String dimensionKey(class_310 mc) {
      if (mc != null && mc.field_1687 != null) {
         try {
            return sanitize(mc.field_1687.method_27983().method_29177().toString());
         } catch (Throwable var2) {
            return "unknown_dimension";
         }
      } else {
         return null;
      }
   }

   // ---------------------------------------------------------------- context

   public String server() {
      return this.server;
   }

   public String dimension() {
      return this.dimension;
   }

   public boolean hasContext() {
      return this.server != null && this.dimension != null;
   }

   /**
    * Привязывает хранилище к текущему серверу/измерению. При смене — сохраняет старое и загружает новое.
    * @return true, если контекст сменился
    */
   public boolean syncContext(class_310 mc) {
      String s = serverKey(mc);
      String d = dimensionKey(mc);
      if (s != null && d != null) {
         if (s.equals(this.server) && d.equals(this.dimension)) {
            return false;
         } else {
            if (this.hasContext() && this.dirty) {
               this.saveAsync();
            }

            this.clearMemory();
            this.server = s;
            this.dimension = d;
            this.load();
            return true;
         }
      } else {
         return false;
      }
   }

   public void unloadContext() {
      if (this.hasContext()) {
         if (this.dirty) {
            this.saveAsync();
         }

         this.clearMemory();
         this.server = null;
         this.dimension = null;
      }
   }

   private void clearMemory() {
      this.hits.clear();
      this.hitsByChunk.clear();
      this.chunks.clear();
      this.marks.clear();
      this.visited.clear();
      this.scanned.clear();
      this.activity.clear();
      this.nextMarkId = 1;
      this.dirty = false;
   }

   // ---------------------------------------------------------------- hits

   public Hit putHit(int x, int y, int z, HitType type, String blockId, int weight) {
      long key = packPos(x, y, z);
      long now = System.currentTimeMillis();
      Hit h = this.hits.get(key);
      if (h == null) {
         h = new Hit();
         h.x = x;
         h.y = y;
         h.z = z;
         h.firstSeen = now;
         this.hits.put(key, h);
         long ck = chunkKey(x >> 4, z >> 4);
         LongOpenHashSet set = this.hitsByChunk.get(ck);
         if (set == null) {
            set = new LongOpenHashSet();
            this.hitsByChunk.put(ck, set);
         }

         set.add(key);
      }

      h.type = type;
      h.blockId = blockId;
      h.lastSeen = now;
      h.weight = weight;
      this.markDirty();
      return h;
   }

   public Hit getHit(int x, int y, int z) {
      return this.hits.get(packPos(x, y, z));
   }

   public int hitCount() {
      return this.hits.size();
   }

   /** Ключи хитов в чанке (может вернуть null). Не модифицировать. */
   public LongOpenHashSet hitKeysInChunk(int cx, int cz) {
      return this.hitsByChunk.get(chunkKey(cx, cz));
   }

   public Hit hitByKey(long key) {
      return this.hits.get(key);
   }

   public void removeHitsInChunk(int cx, int cz) {
      LongOpenHashSet set = this.hitsByChunk.remove(chunkKey(cx, cz));
      if (set != null) {
         LongIterator it = set.iterator();

         while (it.hasNext()) {
            this.hits.remove(it.nextLong());
         }

         this.markDirty();
      }
   }

   public void clearScanData() {
      this.hits.clear();
      this.hitsByChunk.clear();
      this.chunks.clear();
      this.visited.clear();
      this.scanned.clear();
      this.activity.clear();
      this.markDirty();
   }

   // ---------------------------------------------------------------- chunks

   public ChunkSummary chunk(int cx, int cz) {
      long key = chunkKey(cx, cz);
      ChunkSummary s = this.chunks.get(key);
      if (s == null) {
         s = new ChunkSummary();
         s.chunkX = cx;
         s.chunkZ = cz;
         this.chunks.put(key, s);
      }

      return s;
   }

   public ChunkSummary getChunk(int cx, int cz) {
      return this.chunks.get(chunkKey(cx, cz));
   }

   public Collection<ChunkSummary> chunks() {
      return this.chunks.values();
   }

   public int chunkCount() {
      return this.chunks.size();
   }

   // ---------------------------------------------------------------- coverage

   public void addVisited(int cx, int cz) {
      if (this.visited.size() < MAX_VISITED && this.visited.add(chunkKey(cx, cz))) {
         this.markDirty();
      }
   }

   public boolean isVisited(int cx, int cz) {
      return this.visited.contains(chunkKey(cx, cz));
   }

   public int visitedCount() {
      return this.visited.size();
   }

   public void addScanned(int cx, int cz) {
      if (this.scanned.size() < MAX_VISITED && this.scanned.add(chunkKey(cx, cz))) {
         this.markDirty();
      }
   }

   public boolean isScanned(int cx, int cz) {
      return this.scanned.contains(chunkKey(cx, cz));
   }

   public int scannedCount() {
      return this.scanned.size();
   }

   public void removeChunk(int cx, int cz) {
      if (this.chunks.remove(chunkKey(cx, cz)) != null) {
         this.markDirty();
      }
   }

   // ---------------------------------------------------------------- activity

   public void addActivity(Activity a) {
      this.activity.addLast(a);

      while (this.activity.size() > MAX_ACTIVITY) {
         this.activity.pollFirst();
      }
   }

   public void pruneActivity(long maxAgeMs) {
      long border = System.currentTimeMillis() - maxAgeMs;

      while (!this.activity.isEmpty() && this.activity.peekFirst().time < border) {
         this.activity.pollFirst();
      }
   }

   public Collection<Activity> activity() {
      return this.activity;
   }

   public int activityInChunk(int cx, int cz, long sinceMs) {
      int n = 0;

      for (Activity a : this.activity) {
         if (a.time >= sinceMs && a.x >> 4 == cx && a.z >> 4 == cz) {
            n++;
         }
      }

      return n;
   }

   // ---------------------------------------------------------------- marks

   public Mark addMark(String name, int x, int y, int z) {
      Mark m = new Mark();
      m.id = this.nextMarkId++;
      m.name = name;
      m.x = x;
      m.y = y;
      m.z = z;
      m.server = this.server;
      m.dimension = this.dimension;
      m.note = "";
      m.createdAt = System.currentTimeMillis();
      this.marks.add(m);
      this.markDirty();
      return m;
   }

   public Mark findMark(String idOrName) {
      if (idOrName == null) {
         return null;
      } else {
         try {
            int id = Integer.parseInt(idOrName.startsWith("#") ? idOrName.substring(1) : idOrName);

            for (Mark m : this.marks) {
               if (m.id == id) {
                  return m;
               }
            }
         } catch (NumberFormatException var4) {
         }

         for (Mark m : this.marks) {
            if (m.name != null && m.name.equalsIgnoreCase(idOrName)) {
               return m;
            }
         }

         return null;
      }
   }

   public boolean removeMark(Mark m) {
      boolean r = this.marks.remove(m);
      if (r) {
         this.markDirty();
      }

      return r;
   }

   public int clearMarks() {
      int n = this.marks.size();
      this.marks.clear();
      this.markDirty();
      return n;
   }

   public List<Mark> marks() {
      return this.marks;
   }

   // ---------------------------------------------------------------- limits

   /** Удаляет самые дальние хиты/чанки/метки сверх лимитов. Вызывать редко (раз в ~10 c). */
   public void enforceLimits(int px, int pz, int hitLimit, int chunkLimit, int markLimit) {
      if (this.hits.size() > hitLimit) {
         List<Hit> all = new ArrayList<>(this.hits.values());
         all.sort((a, b) -> Long.compare(distSq(b.x, b.z, px, pz), distSq(a.x, a.z, px, pz)));
         int remove = this.hits.size() - hitLimit;

         for (int i = 0; i < remove && i < all.size(); i++) {
            Hit h = all.get(i);
            long key = h.packedPos();
            this.hits.remove(key);
            LongOpenHashSet set = this.hitsByChunk.get(chunkKey(h.x >> 4, h.z >> 4));
            if (set != null) {
               set.remove(key);
               if (set.isEmpty()) {
                  this.hitsByChunk.remove(chunkKey(h.x >> 4, h.z >> 4));
               }
            }
         }

         this.markDirty();
      }

      if (this.chunks.size() > chunkLimit) {
         List<ChunkSummary> all = new ArrayList<>(this.chunks.values());
         all.sort((a, b) -> Long.compare(distSq(b.centerX(), b.centerZ(), px, pz), distSq(a.centerX(), a.centerZ(), px, pz)));
         int remove = this.chunks.size() - chunkLimit;

         for (int i = 0; i < remove && i < all.size(); i++) {
            this.chunks.remove(chunkKey(all.get(i).chunkX, all.get(i).chunkZ));
         }

         this.markDirty();
      }

      while (this.marks.size() > markLimit) {
         this.marks.remove(0);
         this.markDirty();
      }
   }

   public static long distSq(int x1, int z1, int x2, int z2) {
      long dx = (long)x1 - x2;
      long dz = (long)z1 - z2;
      return dx * dx + dz * dz;
   }

   // ---------------------------------------------------------------- persistence

   public void markDirty() {
      if (!this.dirty) {
         this.dirty = true;
         this.dirtySince = System.currentTimeMillis();
      }
   }

   public boolean isDirty() {
      return this.dirty;
   }

   public String lastIoError() {
      return this.lastIoError;
   }

   public long lastSavedAt() {
      return this.lastSavedAt;
   }

   /** Дебаунс-сохранение; вызывать из тика. */
   public void tickSave() {
      if (this.dirty && this.hasContext() && System.currentTimeMillis() - this.dirtySince >= SAVE_DEBOUNCE_MS) {
         this.saveAsync();
      }
   }

   public synchronized Path root() {
      if (this.root == null) {
         try {
            Files.createDirectories(PRIMARY_ROOT);
            this.root = PRIMARY_ROOT;
         } catch (Throwable var4) {
            try {
               Files.createDirectories(FALLBACK_ROOT);
            } catch (Throwable var3) {
            }

            this.root = FALLBACK_ROOT;
         }
      }

      return this.root;
   }

   public Path currentFile() {
      return !this.hasContext() ? null : this.root().resolve(this.server).resolve(this.dimension + ".json");
   }

   /** Снимок делается в главном потоке, сериализация и запись — в фоне. */
   public void saveAsync() {
      if (this.hasContext()) {
         final Path file = this.currentFile();
         final SaveFile snap = new SaveFile();
         snap.server = this.server;
         snap.dimension = this.dimension;
         snap.updatedAt = System.currentTimeMillis();
         snap.nextMarkId = this.nextMarkId;
         snap.hits = new ArrayList<>(this.hits.size());

         for (Hit h : this.hits.values()) {
            snap.hits.add(h.copy());
         }

         snap.chunks = new ArrayList<>(this.chunks.size());

         for (ChunkSummary c : this.chunks.values()) {
            snap.chunks.add(c.copy());
         }

         snap.marks = new ArrayList<>(this.marks.size());

         for (Mark m : this.marks) {
            snap.marks.add(m.copy());
         }

         snap.visited = this.visited.toLongArray();
         snap.scanned = this.scanned.toLongArray();
         this.dirty = false;
         IO.execute(() -> {
            try {
               writeAtomic(file, GSON.toJson(snap));
               this.lastSavedAt = System.currentTimeMillis();
               this.lastIoError = null;
            } catch (Throwable t) {
               this.lastIoError = t.getClass().getSimpleName() + ": " + t.getMessage();
            }
         });
      }
   }

   public static void writeAtomic(Path file, String content) throws Exception {
      Path dir = file.getParent();
      if (dir != null) {
         Files.createDirectories(dir);
      }

      Path temp = file.resolveSibling(file.getFileName().toString() + ".tmp");

      try (Writer w = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
         w.write(content);
      }

      try {
         Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException var8) {
         Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   /** Синхронная загрузка текущего контекста (вызывается при входе/смене измерения и по .bf load). */
   public boolean load() {
      Path file = this.currentFile();
      if (file != null && Files.isRegularFile(file)) {
         try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            SaveFile data = GSON.fromJson(r, SaveFile.class);
            this.hits.clear();
            this.hitsByChunk.clear();
            this.chunks.clear();
            this.marks.clear();
            this.visited.clear();
            this.scanned.clear();
            if (data != null) {
               if (data.hits != null) {
                  for (Hit h : data.hits) {
                     if (h != null && h.type != null) {
                        long key = h.packedPos();
                        this.hits.put(key, h);
                        long ck = chunkKey(h.x >> 4, h.z >> 4);
                        LongOpenHashSet set = this.hitsByChunk.get(ck);
                        if (set == null) {
                           set = new LongOpenHashSet();
                           this.hitsByChunk.put(ck, set);
                        }

                        set.add(key);
                     }
                  }
               }

               if (data.chunks != null) {
                  for (ChunkSummary c : data.chunks) {
                     if (c != null) {
                        if (c.age == null) {
                           c.age = ChunkAge.UNKNOWN;
                        }

                        this.chunks.put(chunkKey(c.chunkX, c.chunkZ), c);
                     }
                  }
               }

               if (data.marks != null) {
                  for (Mark m : data.marks) {
                     if (m != null) {
                        this.marks.add(m);
                     }
                  }
               }

               if (data.visited != null) {
                  for (long v : data.visited) {
                     this.visited.add(v);
                  }
               }

               if (data.scanned != null) {
                  for (long v : data.scanned) {
                     this.scanned.add(v);
                  }
               }

               int maxId = 0;

               for (Mark m : this.marks) {
                  maxId = Math.max(maxId, m.id);
               }

               this.nextMarkId = Math.max(data.nextMarkId, maxId + 1);
            }

            this.dirty = false;
            return true;
         } catch (Throwable t) {
            this.lastIoError = t.getClass().getSimpleName() + ": " + t.getMessage();
            ChatUtils.addChatMessage("§cBaseFinder: ошибка загрузки " + file.getFileName() + " — " + this.lastIoError);
            return false;
         }
      } else {
         return false;
      }
   }

   /** CSV пишется в фоне; путь возвращается сразу. */
   public Path exportCsvAsync(int px, int pz, Runnable onDone) {
      if (!this.hasContext()) {
         return null;
      } else {
         Path file = this.root().resolve(this.server).resolve(this.dimension + "_" + System.currentTimeMillis() + ".csv");
         List<ChunkSummary> list = new ArrayList<>(this.chunks.size());

         for (ChunkSummary c : this.chunks.values()) {
            list.add(c.copy());
         }

         list.sort((a, b) -> Double.compare(b.score, a.score));
         IO.execute(() -> {
            try {
               StringBuilder sb = new StringBuilder(64 + list.size() * 64);
               sb.append("chunkX,chunkZ,x,z,storage,chests,barrels,shulkers,enderChests,furnaces,hoppers,dispensers,spawners,redstone,newChunk,score\n");

               for (ChunkSummary c : list) {
                  sb.append(c.chunkX).append(',').append(c.chunkZ).append(',')
                     .append(c.centerX()).append(',').append(c.centerZ()).append(',')
                     .append(c.storage()).append(',').append(c.chests).append(',').append(c.barrels).append(',')
                     .append(c.shulkers).append(',').append(c.enderChests).append(',').append(c.furnaces).append(',')
                     .append(c.hoppers).append(',').append(c.dispensers).append(',').append(c.spawners).append(',')
                     .append(c.redstone).append(',').append(c.age == null ? "UNKNOWN" : c.age.name()).append(',')
                     .append(String.format(Locale.ROOT, "%.2f", c.score)).append('\n');
               }

               writeAtomic(file, sb.toString());
            } catch (Throwable t) {
               this.lastIoError = t.getClass().getSimpleName() + ": " + t.getMessage();
            }

            if (onDone != null) {
               try {
                  class_310.method_1551().execute(onDone);
               } catch (Throwable var6) {
               }
            }
         });
         return file;
      }
   }

   public static Gson gson() {
      return GSON;
   }

   /** Удобный итератор по ключам хитов чанка, безопасный к null. */
   public Iterator<Hit> hitsInChunk(int cx, int cz) {
      LongOpenHashSet set = this.hitKeysInChunk(cx, cz);
      if (set == null) {
         return java.util.Collections.emptyIterator();
      } else {
         List<Hit> out = new ArrayList<>(set.size());
         LongIterator it = set.iterator();

         while (it.hasNext()) {
            Hit h = this.hits.get(it.nextLong());
            if (h != null) {
               out.add(h);
            }
         }

         return out.iterator();
      }
   }
}
