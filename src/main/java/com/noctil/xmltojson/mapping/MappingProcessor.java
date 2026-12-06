package com.noctil.xmltojson.mapping;

import com.noctil.xmltojson.model.XmlNode;
import org.springframework.batch.item.ItemProcessor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Config-driven mapper from an {@link XmlNode} fragment to a JSON-ready map.
 */
public class MappingProcessor implements ItemProcessor<XmlNode, Map<String, Object>> {

    private final MappingConfig config;

    public MappingProcessor(MappingConfig config) {
        this.config = config;
    }

    @Override
    public Map<String, Object> process(XmlNode item) {
        if (item == null) {
            return null;
        }
        if (!config.getRecordElement().equals(item.name())) {
            throw new IllegalArgumentException("Expected record element '" + config.getRecordElement()
                    + "' but received '" + item.name() + "'");
        }
        return mapFields(item, config.getFields());
    }

    private Map<String, Object> mapFields(XmlNode node, Map<String, FieldMapping> fields) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<String, FieldMapping> entry : fields.entrySet()) {
            FieldMapping field = entry.getValue();
            if (field.getType() == FieldMapping.Type.ARRAY) {
                result.put(entry.getKey(), mapArray(node, field));
            } else {
                String value = resolveScalar(node, field.getSource());
                result.put(entry.getKey(), field.getTransform().apply(value));
            }
        }
        return result;
    }

    private List<Object> mapArray(XmlNode node, FieldMapping field) {
        List<XmlNode> matches = selectNodes(node, field.getSource());
        List<Object> values = new ArrayList<>(matches.size());
        for (XmlNode match : matches) {
            if (field.getItem() == null || field.getItem().isEmpty()) {
                values.add(field.getTransform().apply(match.text()));
            } else {
                values.add(mapFields(match, field.getItem()));
            }
        }
        return values;
    }

    /**
     * Resolves a scalar path. Element path segments are separated by '/'. A final
     * segment beginning with '@' reads an attribute, for example {@code @id}.
     */
    private String resolveScalar(XmlNode node, String path) {
        String[] segments = split(path);
        XmlNode current = node;
        for (int i = 0; i < segments.length; i++) {
            String segment = segments[i];
            if (segment.startsWith("@")) {
                if (i != segments.length - 1) {
                    return null;
                }
                return current.attribute(segment.substring(1)).orElse(null);
            }
            List<XmlNode> children = current.children(segment);
            if (children.isEmpty()) {
                return null;
            }
            current = children.get(0);
        }
        return current.text();
    }

    /**
     * Resolves an element path to all matching nodes. Used for array fields.
     */
    private List<XmlNode> selectNodes(XmlNode node, String path) {
        List<XmlNode> current = List.of(node);
        for (String segment : split(path)) {
            if (segment.startsWith("@")) {
                throw new IllegalArgumentException(
                        "Attribute segment '" + segment + "' cannot be used as an array source");
            }
            List<XmlNode> next = new ArrayList<>();
            for (XmlNode candidate : current) {
                next.addAll(candidate.children(segment));
            }
            current = next;
            if (current.isEmpty()) {
                break;
            }
        }
        return current;
    }

    private static String[] split(String path) {
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("Mapping source path must not be blank");
        }
        return path.split("/");
    }
}
