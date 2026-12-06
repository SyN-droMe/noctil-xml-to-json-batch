package com.noctil.xmltojson.batch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.test.JobLauncherTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBatchTest
@SpringBootTest(properties = "spring.batch.job.enabled=false")
class XmlToJsonJobIntegrationTest {

    @Autowired
    private JobLauncherTestUtils jobLauncherTestUtils;

    @TempDir
    Path tempDir;

    @Test
    void convertsXmlToStreamedJson() throws Exception {
        Path input = copySampleToTemp("recordings.xml");
        Path output = tempDir.resolve("nested/output.json");

        JobParameters parameters = new JobParametersBuilder()
                .addString("inputFile", input.toString())
                .addString("outputFile", output.toString())
                .addString("mappingFile", "classpath:mapping.yaml")
                .toJobParameters();

        JobExecution execution = jobLauncherTestUtils.launchJob(parameters);

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(output).exists();

        JsonNode root = new ObjectMapper().readTree(output.toFile());
        JsonNode recordings = root.get("Recordings");
        assertThat(recordings).isNotNull();
        assertThat(recordings.isArray()).isTrue();
        assertThat(recordings.size()).isEqualTo(2);

        assertThat(recordings.get(0).get("Title").asText()).isEqualTo("ZOVI ME NA PICE 2019");
        assertThat(recordings.get(0).get("MainArtists").get(0).get("Artist").asText()).isEqualTo("JANA");

        assertThat(recordings.get(1).get("Title").asText()).isEqualTo("PRAVI 2017");
        assertThat(recordings.get(1).get("MainArtists").get(0).get("Artist").asText()).isEqualTo("JANA");
    }

    @Test
    void usesExternalMappingConfiguration() throws Exception {
        Path input = copySampleToTemp("recordings.xml");
        Path output = tempDir.resolve("custom.json");
        Path mapping = tempDir.resolve("custom-mapping.yaml");
        Files.writeString(mapping, """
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
                """);

        JobParameters parameters = new JobParametersBuilder()
                .addString("inputFile", input.toString())
                .addString("outputFile", output.toString())
                .addString("mappingFile", mapping.toString())
                .toJobParameters();

        JobExecution execution = jobLauncherTestUtils.launchJob(parameters);

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        JsonNode root = new ObjectMapper().readTree(output.toFile());
        assertThat(root.has("Recordings")).isFalse();
        JsonNode tracks = root.get("Tracks");
        assertThat(tracks).isNotNull();
        assertThat(tracks.size()).isEqualTo(2);
        assertThat(tracks.get(0).get("Song").asText()).isEqualTo("zovi me na pice 2019");
        assertThat(tracks.get(0).get("Performers").get(0).get("Name").asText()).isEqualTo("Jana");
    }

    private Path copySampleToTemp(String fileName) throws Exception {
        Path input = tempDir.resolve(fileName);
        try (InputStream resource = getClass().getResourceAsStream("/recordings.xml")) {
            assertThat(resource).isNotNull();
            Files.writeString(input, new String(resource.readAllBytes(), StandardCharsets.UTF_8));
        }
        return input;
    }
}
