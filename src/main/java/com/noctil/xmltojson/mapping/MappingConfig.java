package com.noctil.xmltojson.mapping;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Root of the external YAML mapping configuration.
 */
@JsonIgnoreProperties(ignoreUnknown = false)
public class MappingConfig {

    private String rootName = "Recordings";
    private String recordElement = "RECORDING";
    private Map<String, FieldMapping> fields = new LinkedHashMap<>();

    public String getRootName() {
        return rootName;
    }

    public void setRootName(String rootName) {
        this.rootName = rootName;
    }

    public String getRecordElement() {
        return recordElement;
    }

    public void setRecordElement(String recordElement) {
        this.recordElement = recordElement;
    }

    public Map<String, FieldMapping> getFields() {
        return fields;
    }

    public void setFields(Map<String, FieldMapping> fields) {
        this.fields = fields == null ? new LinkedHashMap<>() : new LinkedHashMap<>(fields);
    }

    public void validate() {
        if (rootName == null || rootName.isBlank()) {
            throw new IllegalArgumentException("Mapping property 'rootName' must not be blank");
        }
        if (recordElement == null || recordElement.isBlank()) {
            throw new IllegalArgumentException("Mapping property 'recordElement' must not be blank");
        }
        if (fields == null || fields.isEmpty()) {
            throw new IllegalArgumentException("Mapping must define at least one field");
        }
        for (Map.Entry<String, FieldMapping> entry : fields.entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) {
                throw new IllegalArgumentException("Mapping field names must not be blank");
            }
            FieldMapping field = entry.getValue();
            if (field == null) {
                throw new IllegalArgumentException("Mapping for field '" + entry.getKey() + "' is missing");
            }
            field.validate(entry.getKey());
        }
    }
}
