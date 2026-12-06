package com.noctil.xmltojson.json;

import com.fasterxml.jackson.core.JsonEncoding;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ExecutionContext;
import org.springframework.batch.item.ItemStreamException;
import org.springframework.batch.item.ItemStreamWriter;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;

/**
 * Writes the output as a single JSON object:
 *
 * <pre>{"Recordings":[{...},{...}]}</pre>
 *
 * The {@link JsonGenerator} keeps the array open and appends one object per item, so
 * the writer never holds the full result in memory.
 */
public class StreamingJsonWriter implements ItemStreamWriter<Map<String, Object>> {

    private final String outputFile;
    private final String rootName;
    private final ObjectMapper objectMapper;

    private JsonGenerator generator;
    private OutputStream outputStream;

    public StreamingJsonWriter(String outputFile, String rootName) {
        this.outputFile = outputFile;
        this.rootName = rootName;
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public void open(ExecutionContext executionContext) throws ItemStreamException {
        try {
            Path outputPath = Path.of(outputFile).toAbsolutePath().normalize();
            Path parent = outputPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            outputStream = Files.newOutputStream(outputPath,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE);
            generator = objectMapper.createGenerator(outputStream, JsonEncoding.UTF8);
            generator.setPrettyPrinter(new DefaultPrettyPrinter());
            generator.writeStartObject();
            generator.writeFieldName(rootName);
            generator.writeStartArray();
        } catch (IOException e) {
            closeQuietly();
            throw new ItemStreamException("Could not open output file: " + outputFile, e);
        }
    }

    @Override
    public void write(Chunk<? extends Map<String, Object>> chunk) throws Exception {
        if (generator == null) {
            throw new IllegalStateException("Writer has not been opened");
        }
        for (Map<String, Object> item : chunk) {
            generator.writeObject(item);
        }
        generator.flush();
    }

    @Override
    public void update(ExecutionContext executionContext) throws ItemStreamException {
        // Nothing to persist; the output file itself is the state.
    }

    @Override
    public void close() throws ItemStreamException {
        if (generator == null) {
            return;
        }
        try {
            generator.writeEndArray();
            generator.writeEndObject();
            generator.flush();
        } catch (IOException e) {
            throw new ItemStreamException("Could not finalize output file: " + outputFile, e);
        } finally {
            closeQuietly();
        }
    }

    private void closeQuietly() {
        if (generator != null) {
            try {
                generator.close();
            } catch (IOException ignored) {
                // Best effort during cleanup.
            }
            generator = null;
        }
        if (outputStream != null) {
            try {
                outputStream.close();
            } catch (IOException ignored) {
                // Best effort during cleanup.
            }
            outputStream = null;
        }
    }
}
