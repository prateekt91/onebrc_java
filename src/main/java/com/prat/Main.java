package com.prat;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static java.lang.System.out;

public class Main {

    private static final byte NEWLINE = 10;
    private static final byte SEMICOLON = 59;

    private static final int IDX_MIN = 0;
    private static final int IDX_MAX = 1;
    private static final int IDX_SUM = 2;
    private static final int IDX_COUNT = 3;

    private static final int LINE_BUF_SIZE = 256;

    /** {@link FileChannel#map} cannot exceed ~{@link Integer#MAX_VALUE} bytes per region. */
    private static final int MAX_MAP_BYTES = 1 << 29; // 512 MiB windows (safe under int limit)

    public static void main(String[] args) {

        long currentTime = System.currentTimeMillis();

        readFileUsingFileChannel();

        out.println();
        out.printf("Time taken: %.3f s%n", (System.currentTimeMillis() - currentTime) / 1000.0);
    }

    /**
     * Splits the file into non-overlapping [start, end) ranges. Each range ends immediately after a
     * newline when not at EOF, so workers only see complete lines (except optional trailing line without '\n').
     */
    private static List<long[]> computeAlignedChunks(FileChannel fileChannel, long fileSize, long chunkSize)
            throws IOException {
        List<long[]> ranges = new ArrayList<>();
        long pos = 0;
        while (pos < fileSize) {
            long end = Math.min(pos + chunkSize, fileSize);
            if (end < fileSize) {
                end = findNextNewlineAfter(fileChannel, end, fileSize);
            }
            ranges.add(new long[]{pos, end});
            pos = end;
        }
        return ranges;
    }

    /**
     * Returns the index immediately after the first {@code '\n'} at or after {@code from},
     * or {@code fileSize} if there is no newline in the remainder.
     */
    private static long findNextNewlineAfter(FileChannel fileChannel, long from, long fileSize)
            throws IOException {
        long p = from;
        while (p < fileSize) {
            long rem = fileSize - p;
            int window = (int) Math.min(rem, MAX_MAP_BYTES);
            MappedByteBuffer buf = fileChannel.map(FileChannel.MapMode.READ_ONLY, p, window);
            int limit = buf.limit();
            for (int i = 0; i < limit; i++) {
                if (buf.get(i) == NEWLINE) {
                    return p + i + 1L;
                }
            }
            p += window;
        }
        return fileSize;
    }

    private static void readFileUsingFileChannel() {

        try (RandomAccessFile raf = new RandomAccessFile("src/main/resources/measurements.txt", "r");
             FileChannel fileChannel = raf.getChannel();
             ExecutorService executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())) {

            final long chunkSize = 1_000_000L; // 1 MB nominal; extended to line boundary
            long fileSize = fileChannel.size();

            List<long[]> ranges = computeAlignedChunks(fileChannel, fileSize, chunkSize);

            List<Future<Map<String, long[]>>> futures = new ArrayList<>(ranges.size());
            for (long[] range : ranges) {
                long start = range[0];
                long end = range[1];
                futures.add(executor.submit(() -> processChunk(fileChannel, start, end)));
            }

            Map<String, long[]> merged = new HashMap<>(1 << 10);
            for (Future<Map<String, long[]>> future : futures) {
                mergeInto(merged, future.get());
            }

            printResults(merged);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static Map<String, long[]> processChunk(FileChannel fc, long start, long end) throws IOException {
        Map<String, long[]> stats = new HashMap<>();
        if (start >= end) {
            return stats;
        }
        long offset = start;
        long remaining = end - start;

        byte[] lineBuf = new byte[LINE_BUF_SIZE];
        int lineLen = 0;

        while (remaining > 0) {
            int mapSize = (int) Math.min(remaining, MAX_MAP_BYTES);
            MappedByteBuffer buffer = fc.map(FileChannel.MapMode.READ_ONLY, offset, mapSize);
            while (buffer.hasRemaining()) {
                byte b = buffer.get();
                if (b == NEWLINE) {
                    if (lineLen > 0) {
                        accumulateLine(lineBuf, lineLen, stats);
                        lineLen = 0;
                    }
                } else {
                    if (lineLen >= lineBuf.length) {
                        throw new IllegalStateException("Line longer than buffer: " + lineLen);
                    }
                    lineBuf[lineLen++] = b;
                }
            }
            offset += mapSize;
            remaining -= mapSize;
        }
        if (lineLen > 0) {
            accumulateLine(lineBuf, lineLen, stats);
        }
        return stats;
    }

    private static void accumulateLine(byte[] buffer, int len, Map<String, long[]> stats) {
        int seperator = -1;
        for (int i = 0; i < len; i++) {
            if (buffer[i] == SEMICOLON) {
                seperator = i;
                break;
            }
        }
        if (seperator < 0) {
            return;
        }

        String name = new String(buffer, 0, seperator);
        long temp = parseTemp(buffer, seperator + 1, len);

        long[] s = stats.get(name);
        if (s == null) {
            stats.put(name, new long[]{temp, temp, temp, 1});
        } else {
            if (temp < s[IDX_MIN]) {
                s[IDX_MIN] = temp;
            }
            if (temp > s[IDX_MAX]) {
                s[IDX_MAX] = temp;
            }
            s[IDX_SUM] += temp;
            s[IDX_COUNT] += 1;
        }
    }

    /** Temperature in tenths (e.g. -12.3 -> -123). */
    private static long parseTemp(byte[] buffer, int start, int end) {
        boolean negative = buffer[start] == '-';
        long val = 0;
        for (int i = negative ? start + 1 : start; i < end; i++) {
            byte b = buffer[i];
            if (b != '.') {
                val = val * 10 + (b - '0');
            }
        }
        return negative ? -val : val;
    }

    private static void mergeInto(Map<String, long[]> acc, Map<String, long[]> part) {
        for (Map.Entry<String, long[]> e : part.entrySet()) {
            String k = e.getKey();
            long[] v = e.getValue();
            long[] a = acc.get(k);
            if (a == null) {
                acc.put(k, new long[]{v[IDX_MIN], v[IDX_MAX], v[IDX_SUM], v[IDX_COUNT]});
            } else {
                a[IDX_MIN] = Math.min(a[IDX_MIN], v[IDX_MIN]);
                a[IDX_MAX] = Math.max(a[IDX_MAX], v[IDX_MAX]);
                a[IDX_SUM] += v[IDX_SUM];
                a[IDX_COUNT] += v[IDX_COUNT];
            }
        }
    }

    private static void printResults(Map<String, long[]> stats) {
        new TreeMap<>(stats).forEach((name, s) -> out.printf(
                "%s=%.1f/%.1f/%.1f%n",
                name,
                s[IDX_MIN] / 10.0,
                s[IDX_SUM] / 10.0 / s[IDX_COUNT],
                s[IDX_MAX] / 10.0));
    }
}
