package com.prat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Main {
    static void main() {

        var currentTime = System.currentTimeMillis();
        readFileBufferedReader();

        readFileUsingFileChannel();

        System.out.println("Time taken: " + (System.currentTimeMillis() - currentTime) + " ms");

    }

    private static void readFileUsingFileChannel() {

        try(FileChannel fileChannel = new RandomAccessFile("src/main/resources/test.txt", "r").getChannel()) {

            final long CHUNK_SIZE = 1000000; // 1MB chunks; adjust as needed
            long fileSize = fileChannel.size();
            long position = 0;

            while(position < fileSize) {
                long remaining = fileSize - position;
                long chunkSize = Math.min(CHUNK_SIZE, remaining);

                MappedByteBuffer buffer = fileChannel.map(FileChannel.MapMode.READ_ONLY, position, chunkSize);
                byte[] bytes = new byte[(int) chunkSize];
                buffer.get(bytes);

                System.out.println(new String(bytes));

                position += chunkSize;
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void readFileBufferedReader() {
                try {
            //Read the file
            Path filePath = Paths.get("src/main/resources/test.txt");

            try(BufferedReader br = Files.newBufferedReader(filePath)) {
                String line;
                while((line = br.readLine()) != null) {
                    System.out.println(line);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
