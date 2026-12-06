package com.noctil.xmltojson.mapping;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads the external XML-to-JSON mapping. The location can be a classpath resource
 * ({@code classpath:mapping.yaml}) or a normal filesystem path.
 */
@Component
public class MappingLoader {

    private final ResourceLoader resourceLoader;
    private final ObjectMapper yamlMapper;

    public MappingLoader(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
        this.yamlMapper = JsonMapper.builder(new YAMLFactory())
                .enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS)
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }

    public MappingConfig load(String location) {
        String resolvedLocation = (location == null || location.isBlank())
                ? "classpath:mapping.yaml"
                : location.trim();

        Resource resource = resolve(resolvedLocation);
        if (!resource.exists() || !resource.isReadable()) {
            throw new IllegalArgumentException("Mapping file not found or not readable: " + resolvedLocation);
        }

        try (InputStream inputStream = resource.getInputStream()) {
            MappingConfig config = yamlMapper.readValue(inputStream, MappingConfig.class);
            if (config == null) {
                throw new IllegalArgumentException("Mapping file is empty: " + resolvedLocation);
            }
            config.validate();
            return config;
        } catch (IOException e) {
            throw new IllegalArgumentException("Could not read mapping file: " + resolvedLocation, e);
        }
    }

    private Resource resolve(String location) {
        if (location.startsWith("classpath:")
                || location.startsWith("file:")
                || location.contains("://")) {
            return resourceLoader.getResource(location);
        }
        Path path = Path.of(location);
        if (Files.exists(path)) {
            return new FileSystemResource(path);
        }
        return resourceLoader.getResource(location);
    }
}
