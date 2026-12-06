# XML → JSON with Spring Batch

## Task

Stream a large `SDEG-PLAYED-RECORDINGS` XML file and emit:

```json
{
  "Recordings": [
    {
      "Title": "ZOVI ME NA PICE 2019",
      "MainArtists": [{ "Artist": "JANA" }]
    }
  ]
}
```

Requirements covered:

- `RECORDINGS/RECORDING` → one object in the `Recordings` array
- `RECORDING-TITLE-COLLECTING-SOCIETY` → `Title`, uppercased
- `MAIN-ARTIST-NAME-COLLECTING-SOCIETY` → `MainArtists[].Artist`, uppercased
- Streaming input and output, not whole-file buffering
- Spring Batch
- Input/output filenames as job parameters
- Configurable XML → JSON mapping

## Approach

```text
XML → StaxEventItemReader → MappingProcessor → StreamingJsonWriter → JSON
```

- **Reader** — Spring Batch `StaxEventItemReader` with a custom unmarshaller. Only the current `<RECORDING>` fragment is materialised.
- **Processor** — maps each fragment using `mapping.yaml`; no XML field names are hard-coded in Java.
- **Writer** — Jackson `JsonGenerator` appends records directly to the output file, so the result is never collected in a `List`.
- **Spring Batch step** — chunk-oriented (`app.chunk-size`, default `100`); job metadata uses in-memory H2.

## Build and run

Requires Java 17. Maven Wrapper is included.

```bash
./mvnw clean package
```

```bash
java -jar target/xml-to-json-batch-1.0.0.jar \
  inputFile=examples/recordings.xml \
  outputFile=output/recordings.json
```

Windows PowerShell:

```powershell
.\mvnw.cmd clean package
java -jar target\xml-to-json-batch-1.0.0.jar inputFile=examples/recordings.xml outputFile=output/recordings.json
```

Job parameters are passed **without `--`**; Spring Boot treats `--name=value` as an application property.

| Parameter | Required | Description |
| --- | --- | --- |
| `inputFile` | yes | Source XML file |
| `outputFile` | yes | Output JSON file; parent directories are created |
| `mappingFile` | no | Mapping path; defaults to `classpath:mapping.yaml` |

## Configurable mapping

Default mapping: [`src/main/resources/mapping.yaml`](src/main/resources/mapping.yaml).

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

- `source` — path relative to `<RECORDING>`; `/` navigates child elements, `@name` reads an attribute.
- `type` — `scalar` (default) or `array`.
- `transform` — `none`, `uppercase`, `lowercase`, `trim`.
- `item` — fields for each object in an array; omit it for an array of scalar values.
- Unknown keys or missing `source` values fail at startup.

An alternative mapping is in [`examples/custom-mapping.yaml`](examples/custom-mapping.yaml).

## Verification

- `./mvnw test` — 10 tests, all passing.
- Tests cover uppercase mapping, multiple artists, missing values, job-parameter validation, end-to-end conversion, and an external custom mapping.
- Sample output matches [`examples/expected-output.json`](examples/expected-output.json).
- Large-file check: 200,000 recordings, 92.2 MiB input, processed with `-Xmx128m` in about 13.7 seconds.

```bash
python scripts/generate_large_xml.py 200000 output/large.xml
java -Xmx128m -jar target/xml-to-json-batch-1.0.0.jar \
  inputFile=output/large.xml outputFile=output/large.json
```

## Notes and assumptions

- `HEADER` is not emitted; only `RECORDINGS/RECORDING` records are required.
- Malformed/missing values map to `null`; a missing array maps to `[]`.
- The writer truncates its output on open and the reader does not save item state, so a restart reprocesses the whole file instead of appending to partial JSON.
- H2 is in-memory for a self-contained submission; production would use a persistent Spring Batch metadata store.
- `NUMBER-OF-RECORDINGS` is not used; the output contains the records actually read.
- StAX uses Spring's defensive XML input factory; the DOM fallback disables DTDs and external entities.
