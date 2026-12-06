package com.noctil.xmltojson.mapping;

import com.noctil.xmltojson.model.XmlNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

class MappingProcessorTest {

    private MappingProcessor processor;

    @BeforeEach
    void setUp() {
        MappingConfig config = new MappingLoader(new DefaultResourceLoader()).load("classpath:mapping.yaml");
        processor = new MappingProcessor(config);
    }

    @Test
    void mapsTitleAndArtistsToUppercase() {
        XmlNode recording = recording("Zovi me na pice 2019", "Jana");

        Map<String, Object> result = processor.process(recording);

        assertThat(result).containsExactly(
                entry("Title", "ZOVI ME NA PICE 2019"),
                entry("MainArtists", List.of(Map.of("Artist", "JANA"))));
    }

    @Test
    void mapsEveryMainArtistInDocumentOrder() {
        XmlNode recording = recording("Song", "First Artist", "Second Artist");

        Map<String, Object> result = processor.process(recording);

        assertThat(result.get("MainArtists")).isEqualTo(List.of(
                Map.of("Artist", "FIRST ARTIST"),
                Map.of("Artist", "SECOND ARTIST")));
    }

    @Test
    void missingOptionalSourceBecomesNull() {
        XmlNode recording = new XmlNode("RECORDING", Map.of(), "", List.of());

        Map<String, Object> result = processor.process(recording);

        assertThat(result.get("Title")).isNull();
        assertThat(result.get("MainArtists")).isEqualTo(List.of());
    }

    @Test
    void readsAttributesWhenMappingUsesAtPrefix() {
        MappingConfig config = new MappingConfig();
        FieldMapping id = new FieldMapping();
        id.setSource("@id");
        config.setFields(Map.of("Id", id));

        XmlNode recording = new XmlNode("RECORDING", Map.of("id", "recording-123"), "", List.of());

        assertThat(new MappingProcessor(config).process(recording)).containsEntry("Id", "recording-123");
    }

    private XmlNode recording(String title, String... artists) {
        List<XmlNode> mainArtists = new ArrayList<>();
        for (String artist : artists) {
            Map<String, String> attributes = new LinkedHashMap<>();
            XmlNode name = new XmlNode("MAIN-ARTIST-NAME-COLLECTING-SOCIETY", attributes, artist, List.of());
            mainArtists.add(new XmlNode("MAIN-ARTIST", Map.of(), "", List.of(name)));
        }
        List<XmlNode> children = List.of(
                new XmlNode("RECORDING-TITLE-COLLECTING-SOCIETY", Map.of(), title, List.of()),
                new XmlNode("MAIN-ARTISTS", Map.of(), "", mainArtists));
        return new XmlNode("RECORDING", Map.of(), "", children);
    }
}
