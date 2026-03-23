# onebrc

A Java solution inspired by the [1 Billion Row Challenge](https://github.com/gunnarmorling/1brc): read a large `StationName;temperature` file and print **min / mean / max** per station, fast.

## What it does

- Opens `src/main/resources/measurements.txt` via `RandomAccessFile` / `FileChannel`
- Splits the file into ~1 MB chunks, aligned to **line boundaries** so workers never split a row
- Processes chunks in parallel (`Executors.newFixedThreadPool` with `availableProcessors()` threads)
- Uses **memory-mapped regions** (`FileChannel.map`) in ≤512 MiB windows
- Parses temperatures as **fixed-point tenths** (e.g. `-12.3` → `-123`) with minimal allocation
- Merges per-chunk stats on the main thread and prints stations sorted by name as `name=min/mean/max` (one decimal)

## Requirements

- **JDK** matching the project compiler level (see `pom.xml`; currently **Java 26** for `source` / `target`)
- **Apache Maven** 3.6+

## Input format

Each line:

```text
<station name>;<temperature>
```

Example:

```text
Hamburg;12.0
Bulawayo;22.1
```

Temperatures may be negative and use a single decimal place. The program expects the file at:

`src/main/resources/measurements.txt`

(relative to the **current working directory** when you run the app).

## Build

From the project root (directory that contains `pom.xml`):

```bash
mvn -q compile
```

## Run

Run from the same project root so the relative path to `measurements.txt` resolves:

```bash
java -cp target/classes com.prat.Main
```

On Windows (PowerShell), the same command works if `java` is on your `PATH`.

## Output

For each station, one line:

```text
<name>=<min>/<mean>/<max>
```

Values are formatted with one decimal place. After the table, a blank line and the elapsed time in seconds are printed.

## Further reading

See [EXPLANATION.md](EXPLANATION.md) for a detailed walkthrough of the design (chunking, mapping, parsing, and merge logic).

## License

No license file is present in this repository; add one if you intend to distribute the project.
