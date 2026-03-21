package com.prat;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static java.lang.System.out;

public class Main {
    static void main() {

        var currentTime = System.currentTimeMillis();

        readFileUsingFileChannel();

        out.println();
        out.printf("Time taken: %.3f s%n", (System.currentTimeMillis() - currentTime) / 1000.0);

    }

    private static void readFileUsingFileChannel() {

        try (RandomAccessFile raf = new RandomAccessFile("src/main/resources/test.txt", "r");
             FileChannel fileChannel = raf.getChannel();
             ExecutorService executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());) {

            final long CHUNK_SIZE = 1000000; // 1MB chunks; adjust as needed
            long fileSize = fileChannel.size();

            // parallelizing chunks across threads.
            executor.execute(() -> {
                try {
                    long position = 0;
                    while (position < fileSize) {
                        long remaining = fileSize - position;
                        long chunkSize = Math.min(CHUNK_SIZE, remaining);

                        MappedByteBuffer buffer = null;

                        buffer = fileChannel.map(FileChannel.MapMode.READ_ONLY, position, chunkSize);


                        printToConsole(buffer);

                        position += chunkSize;
                    }
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            });

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void printToConsole(MappedByteBuffer buffer) {

        StringBuilder lineBuffer = new StringBuilder();
        // process data directly from MappedByteBuffer and print it without copying to byte[]
        out.print("{");
        while (buffer.hasRemaining()) {
            char c = (char) buffer.get();
            if (c == '\n') {
                String line = lineBuffer.toString();
                String[] parts = line.split(";");
                if (parts.length == 2) {
                    String stationName = parts[0].trim();
                    String temperature = parts[1].trim();
                    out.print(stationName + " " + temperature + ", ");
                }
                lineBuffer = new StringBuilder();
            } else {
                lineBuffer.append(c);
            }

        }
        out.print("}");
    }

}
