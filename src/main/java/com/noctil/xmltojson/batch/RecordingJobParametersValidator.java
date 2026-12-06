package com.noctil.xmltojson.batch;

import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersInvalidException;
import org.springframework.batch.core.JobParametersValidator;
import org.springframework.util.StringUtils;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Fails fast with a useful message when required file parameters are missing.
 */
public class RecordingJobParametersValidator implements JobParametersValidator {

    @Override
    public void validate(JobParameters parameters) throws JobParametersInvalidException {
        if (parameters == null) {
            throw new JobParametersInvalidException("Job parameters are required");
        }

        Path input = requireFile(parameters, "inputFile");
        Path output = requirePath(parameters, "outputFile");

        if (!Files.isRegularFile(input) || !Files.isReadable(input)) {
            throw new JobParametersInvalidException("inputFile must be a readable regular file: " + input);
        }
        if (Files.exists(output) && Files.isDirectory(output)) {
            throw new JobParametersInvalidException("outputFile must be a file, not a directory: " + output);
        }
        if (input.toAbsolutePath().normalize().equals(output.toAbsolutePath().normalize())) {
            throw new JobParametersInvalidException("inputFile and outputFile must be different files");
        }

        String mappingFile = parameters.getString("mappingFile");
        if (StringUtils.hasText(mappingFile)) {
            validateMappingLocation(mappingFile);
        }
    }

    private Path requireFile(JobParameters parameters, String name) throws JobParametersInvalidException {
        String value = parameters.getString(name);
        if (!StringUtils.hasText(value)) {
            throw new JobParametersInvalidException("Missing required job parameter: " + name);
        }
        return Path.of(value);
    }

    private Path requirePath(JobParameters parameters, String name) throws JobParametersInvalidException {
        String value = parameters.getString(name);
        if (!StringUtils.hasText(value)) {
            throw new JobParametersInvalidException("Missing required job parameter: " + name);
        }
        return Path.of(value);
    }

    private void validateMappingLocation(String mappingFile) throws JobParametersInvalidException {
        if (mappingFile.startsWith("classpath:") || mappingFile.contains("://")) {
            return;
        }
        String path = mappingFile.startsWith("file:") ? mappingFile.substring("file:".length()) : mappingFile;
        Path mappingPath = Path.of(path);
        if (!Files.isRegularFile(mappingPath) || !Files.isReadable(mappingPath)) {
            throw new JobParametersInvalidException(
                    "mappingFile must be a readable file or classpath resource: " + mappingFile);
        }
    }
}
