package com.prat;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class ReadUsingBufferReader {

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
