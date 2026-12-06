# Noctil XML → JSON Spring Batch

[![build](https://github.com/SyN-droMe/noctil-xml-to-json-batch/actions/workflows/build.yml/badge.svg)](https://github.com/SyN-droMe/noctil-xml-to-json-batch/actions/workflows/build.yml)

A streaming **Spring Batch** application that converts a large `SDEG-PLAYED-RECORDINGS` XML file into the required JSON format without loading the whole document into memory.

## Problem

Each `RECORDINGS/RECORDING` element must become one object in a top-level `Recordings` JSON array:

| XML element | JSON property |
| --- | --- |
| `RECORDING-TITLE-COLLECTING-SOCIETY` | `Title` |
| `MAIN-ARTIST-NAME-COLLECTING-SOCIETY` | `Artist` (inside `MainArtists`) |

`Title` and `Artist` values must be uppercased. Input/output file names must be parameters, the XML → JSON mapping must be configurable, and the solution must use Spring Batch.

Expected output for the supplied example:

```json
{
  "Recordings": [
    {
      "Title": "ZOVI ME NA PICE 2019",
      "MainArtists": [{ "Artist": "JANA" }]
    },
    {
      "Title": "PRAVI 2017",
      "MainArtists": [{ "Artist": "JANA" }]
    }
  ]
}
```

## Solution overview

```text
XML file
   │
   ▼
StaxEventItemReader  (StAX: one <RECORDING> fragment at a time)
   │
   ▼
XmlNodeUnmarshaller  (small immutable XmlNode tree per fragment)
   │
   ▼
MappingProcessor     (paths/transforms loaded from mapping.yaml)
   │
   ▼  chunks of 100 records
StreamingJsonWriter  (Jackson JsonGenerator appends to one JSON array)
   │
   ▼
JSON file
```

Key points:

- **Bounded memory** — StAX reads the XML as an event stream, and only the current `<RECORDING>` fragment plus the current chunk are retained. Jackson writes each record directly to disk.
- **No fixed XML bean** — the XML fragment is converted into a small generic `XmlNode`, so field names and output structure are not hard-coded in Java.
- **Configurable mapping** — `mapping.yaml` controls the output root, the record element, field names, source paths, array handling and transforms.
- **Spring Batch** — one chunk-oriented step with a reader, processor and writer; job metadata is stored in an in-memory H2 database for this exercise.
- **Parameterized files** — `inputFile`, `outputFile`, and optional `mappingFile` are job parameters.
- **Fail-fast validation** — missing/unreadable input, a directory as output, input == output, or a missing mapping file fail before any records are read.

## Requirements

- Java 17+
- No local Maven installation is required; the Maven Wrapper is included.

## Build and test

```bash
# Linux / macOS
./mvnw clean test
./mvnw clean package

# Windows PowerShell
.\mvnw.cmd clean test
.\mvnw.cmd clean package
```

The executable JAR is written to `target/xml-to-json-batch-1.0.0.jar`.

## Run

Spring Boot's batch runner receives **job parameters as non-option arguments** (without `--`):

```bash
java -jar target/xml-to-json-batch-1.0.0.jar \
  inputFile=examples/recordings.xml \
  outputFile=output/recordings.json
```

Windows PowerShell:

```powershell
java -jar target\xml-to-json-batch-1.0.0.jar inputFile=examples/recordings.xml outputFile=output\recordings.json
```

Use a custom mapping file:

```bash
java -jar target/xml-to-json-batch-1.0.0.jar \
  inputFile=examples/recordings.xml \
  outputFile=output/recordings.json \
  mappingFile=examples/custom-mapping.yaml
```

> `--inputFile=...` is interpreted by Spring Boot as an application property, not as a batch job parameter. Use `inputFile=...` for this runner.

### Job parameters

| Parameter | Required | Description |
| --- | --- | --- |
| `inputFile` | yes | Path to the source XML file |
| `outputFile` | yes | Path to the JSON file to create (parent directories are created automatically) |
| `mappingFile` | no | Mapping path; defaults to `classpath:mapping.yaml`. Accepts a filesystem path, `classpath:` or `file:` location |

Chunk size defaults to 100 and can be changed with the Spring property `app.chunk-size`, for example:

```bash
java -jar target/xml-to-json-batch-1.0.0.jar \
  --app.chunk-size=500 \
  inputFile=examples/recordings.xml outputFile=output/recordings.json
```

## Configurable XML → JSON mapping

The default mapping is [`src/main/resources/mapping.yaml`](src/main/resources/mapping.yaml):

```yaml
rootName: Recordings
recordElement: RECORDING

fields:
  Title:
    source: RECORDING-TITLE-COLLECTING-SOCIETY
    transform: uppercase

  MainArtists:
    source: MAIN-ARTISTS/MAIN-ARTIST
    type: array
    item:
      Artist:
        source: MAIN-ARTIST-NAME-COLLECTING-SOCIETY
        transform: uppercase
```

Mapping rules:

- `rootName` — name of the top-level JSON property.
- `recordElement` — XML element that represents one record.
- `fields` — ordered output properties. The YAML order is preserved in the JSON.
- `source` — path relative to the record element. `/` navigates child elements. A final segment beginning with `@` reads an XML attribute, for example `@id`.
- `type` — `scalar` (default) or `array`.
- `transform` — `none`, `uppercase`, `lowercase`, or `trim`.
- `item` — for an array of objects, the fields to build inside each array element. If `item` is omitted, the array contains scalar values.

Example of a different mapping that changes both the JSON shape and field names:

```yaml
rootName: Tracks
recordElement: RECORDING
fields:
  Song:
    source: RECORDING-TITLE-COLLECTING-SOCIETY
    transform: lowercase
  Performers:
    source: MAIN-ARTISTS/MAIN-ARTIST
    type: array
    item:
      Name:
        source: MAIN-ARTIST-NAME-COLLECTING-SOCIETY
```

Unknown mapping keys and missing `source` values fail at startup with a clear error.

## Large-file behaviour

The implementation deliberately avoids `DocumentBuilder.parse(wholeFile)` and avoids buffering the output in a `List`.

A reproducible check is included:

```bash
python scripts/generate_large_xml.py 200000 output/large.xml
java -Xmx128m -jar target/xml-to-json-batch-1.0.0.jar \
  inputFile=output/large.xml outputFile=output/large.json
```

On the development machine used for this exercise:

- input: **92.2 MiB**, 200,000 recordings
- heap limit: **128 MiB**
- output: 23 MB JSON, 200,000 objects
- time: about **13.7 seconds**

The input file is much larger than the heap limit, which demonstrates that the document is not loaded into memory.

## Tests

```bash
./mvnw test
```

The test suite covers:

- uppercase title/artist mapping
- multiple artists in document order
- missing optional values
- job parameter validation
- an end-to-end Spring Batch job run
- an end-to-end run with an **external custom mapping** that changes root name, field names and transforms

## Project structure

```text
src/main/java/com/noctil/xmltojson/
├── XmlToJsonBatchApplication.java
├── batch/
│   ├── BatchConfiguration.java
│   └── RecordingJobParametersValidator.java
├── json/
│   └── StreamingJsonWriter.java
├── mapping/
│   ├── FieldMapping.java
│   ├── MappingConfig.java
│   ├── MappingLoader.java
│   ├── MappingProcessor.java
│   └── Transform.java
├── model/
│   └── XmlNode.java
└── xml/
    └── XmlNodeUnmarshaller.java
```

Supporting files:

- `examples/recordings.xml` — the supplied sample
- `examples/expected-output.json` — expected result
- `scripts/generate_large_xml.py` — streaming large-file generator
- `src/main/resources/mapping.yaml` — default configurable mapping

## Design notes and limitations

- **StAX security** — `StaxEventItemReader` uses Spring's defensive `XMLInputFactory`; the DOM fallback in the unmarshaller disables DTDs and external entities.
- **Uppercasing** uses `Locale.ROOT`, so results are not affected by the machine locale.
- **Writer restart semantics** — the reader disables saved item state and the writer truncates its target on open. A restarted execution reprocesses the whole file rather than appending to a partially written JSON document.
- **Job repository** — H2 in-memory is used to keep the exercise self-contained. For production, point Spring Batch at a persistent database.
- **Header data** — `HEADER` is not part of the requested output; only `RECORDINGS/RECORDING` elements are emitted.
- **Malformed records** — a malformed source value becomes `null`; a missing array becomes `[]`. The job does not skip malformed XML.
