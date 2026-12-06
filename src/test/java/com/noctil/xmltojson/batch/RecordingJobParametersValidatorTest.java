package com.noctil.xmltojson.batch;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.JobParametersInvalidException;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecordingJobParametersValidatorTest {

    private final RecordingJobParametersValidator validator = new RecordingJobParametersValidator();

    @TempDir
    Path tempDir;

    @Test
    void acceptsExistingInputAndOutputPath() throws Exception {
        Path input = Files.writeString(tempDir.resolve("input.xml"), "<root/>");
        Path output = tempDir.resolve("output.json");

        JobParameters parameters = new JobParametersBuilder()
                .addString("inputFile", input.toString())
                .addString("outputFile", output.toString())
                .toJobParameters();

        assertThatCode(() -> validator.validate(parameters)).doesNotThrowAnyException();
    }

    @Test
    void rejectsMissingInput() {
        JobParameters parameters = new JobParametersBuilder()
                .addString("outputFile", tempDir.resolve("output.json").toString())
                .toJobParameters();

        assertThatThrownBy(() -> validator.validate(parameters))
                .isInstanceOf(JobParametersInvalidException.class)
                .hasMessageContaining("inputFile");
    }

    @Test
    void rejectsNonExistentInput() {
        JobParameters parameters = new JobParametersBuilder()
                .addString("inputFile", tempDir.resolve("missing.xml").toString())
                .addString("outputFile", tempDir.resolve("output.json").toString())
                .toJobParameters();

        assertThatThrownBy(() -> validator.validate(parameters))
                .isInstanceOf(JobParametersInvalidException.class)
                .hasMessageContaining("readable regular file");
    }

    @Test
    void rejectsInputUsedAsOutput() throws Exception {
        Path input = Files.writeString(tempDir.resolve("input.xml"), "<root/>");

        JobParameters parameters = new JobParametersBuilder()
                .addString("inputFile", input.toString())
                .addString("outputFile", input.toString())
                .toJobParameters();

        assertThatThrownBy(() -> validator.validate(parameters))
                .isInstanceOf(JobParametersInvalidException.class)
                .hasMessageContaining("different files");
    }
}
