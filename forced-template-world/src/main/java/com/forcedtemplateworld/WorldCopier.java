package com.forcedtemplateworld;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Unzips a world template into a save folder as an exact, unmodified copy. */
public final class WorldCopier {
    private WorldCopier() {}

    /** Thrown when the player cancels the copy. */
    public static final class CancelledException extends IOException {
        public CancelledException() {
            super("Cancelled");
        }
    }

    /** Shared between the copy thread and the progress screen. */
    public static final class Progress {
        private final AtomicLong done = new AtomicLong();
        private volatile long total = -1;
        private volatile boolean cancelled;

        public long done() { return done.get(); }
        /** Total uncompressed bytes, or -1 while still unknown. */
        public long total() { return total; }
        public void cancel() { cancelled = true; }
        public boolean isCancelled() { return cancelled; }

        /** 0..1, or -1 if unknown. */
        public float fraction() {
            long t = total;
            return t <= 0 ? -1 : Math.min(1f, (float) done.get() / t);
        }

        void add(long n) { done.addAndGet(n); }
        void setTotal(long t) { total = t; }
        void checkCancelled() throws CancelledException {
            if (cancelled) throw new CancelledException();
        }
    }

    /** The world name stored in the template's level.dat (used to name the save folder). */
    public static String readLevelName(Path zipPath) throws IOException {
        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            String root = findWorldRoot(zip);
            if (root == null) throw new IOException("No level.dat found in " + zipPath.getFileName());
            try (InputStream in = zip.getInputStream(zip.getEntry(root + "level.dat"))) {
                CompoundTag tag = NbtIo.readCompressed(in, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                String name = tag.getCompound("Data").getString("LevelName").trim();
                return name.isEmpty() ? "New World" : name;
            }
        }
    }

    /** Extracts {@code zipPath} into {@code worldDir} (which must not exist yet). Deletes the folder again on failure or cancel. */
    public static void copyWorld(Path zipPath, Path worldDir, Progress progress) throws IOException {
        if (Files.exists(worldDir)) throw new IOException("Target world folder already exists: " + worldDir);
        try {
            extract(zipPath, worldDir, progress);
            progress.checkCancelled();
        } catch (IOException | RuntimeException e) {
            deleteQuietly(worldDir);
            throw e;
        }
    }

    private static void extract(Path zipPath, Path worldDir, Progress progress) throws IOException {
        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            String root = findWorldRoot(zip);
            if (root == null) {
                throw new IOException("No level.dat found in " + zipPath.getFileName());
            }
            Path target = worldDir.toAbsolutePath().normalize();
            Files.createDirectories(target);
            progress.setTotal(totalSize(zip, root));
            byte[] buffer = new byte[1 << 16];

            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                progress.checkCancelled();
                ZipEntry entry = entries.nextElement();
                String name = entry.getName().replace('\\', '/');
                if (!name.startsWith(root) || isJunk(name)) continue;
                String relative = name.substring(root.length());
                if (relative.isEmpty()) continue;

                Path out = target.resolve(relative).normalize();
                if (!out.startsWith(target)) {
                    throw new IOException("Unsafe path in template zip: " + name);
                }
                if (entry.isDirectory()) {
                    Files.createDirectories(out);
                } else {
                    Files.createDirectories(out.getParent());
                    try (InputStream in = zip.getInputStream(entry);
                         OutputStream os = Files.newOutputStream(out)) {
                        int n;
                        while ((n = in.read(buffer)) > 0) {
                            os.write(buffer, 0, n);
                            progress.add(n);
                            progress.checkCancelled();
                        }
                    }
                }
            }
        }
    }

    private static long totalSize(ZipFile zip, String root) {
        long total = 0;
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry e = entries.nextElement();
            String name = e.getName().replace('\\', '/');
            if (e.isDirectory() || !name.startsWith(root) || isJunk(name)) continue;
            if (e.getSize() < 0) return -1; // size not recorded: progress shown as unknown
            total += e.getSize();
        }
        return total;
    }

    /** Returns the path prefix (e.g. "" or "MySkyblock/") of the shallowest level.dat in the zip. */
    @Nullable
    private static String findWorldRoot(ZipFile zip) {
        String best = null;
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry e = entries.nextElement();
            String name = e.getName().replace('\\', '/');
            if (e.isDirectory() || isJunk(name)) continue;
            if (name.equals("level.dat") || name.endsWith("/level.dat")) {
                String prefix = name.substring(0, name.length() - "level.dat".length());
                if (best == null || depth(prefix) < depth(best)) best = prefix;
            }
        }
        return best;
    }

    private static boolean isJunk(String name) {
        return name.startsWith("__MACOSX/") || name.endsWith(".DS_Store");
    }

    private static int depth(String prefix) {
        return (int) prefix.chars().filter(c -> c == '/').count();
    }

    private static void deleteQuietly(Path dir) {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            List<Path> paths = new ArrayList<>(walk.sorted(Comparator.reverseOrder()).toList());
            for (Path p : paths) Files.deleteIfExists(p);
        } catch (IOException e) {
            ForcedTemplateWorld.LOGGER.warn("Could not clean up partially created world {}", dir, e);
        }
    }
}
