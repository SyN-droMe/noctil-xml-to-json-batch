package com.noctil.xmltojson.mapping;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Describes how one JSON property is produced from the XML record.
 */
@JsonIgnoreProperties(ignoreUnknown = false)
public class FieldMapping {

    public enum Type {
        SCALAR,
        ARRAY
    }

    private String source;
    private Type type = Type.SCALAR;
    private Transform transform = Transform.NONE;
    private Map<String, FieldMapping> item = new LinkedHashMap<>();

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type == null ? Type.SCALAR : type;
    }

    public Transform getTransform() {
        return transform;
    }

    public void setTransform(Transform transform) {
        this.transform = transform == null ? Transform.NONE : transform;
    }

    public Map<String, FieldMapping> getItem() {
        return item;
    }

    public void setItem(Map<String, FieldMapping> item) {
        this.item = item == null ? new LinkedHashMap<>() : new LinkedHashMap<>(item);
    }

    public void validate(String path) {
        if (source == null || source.isBlank()) {
            throw new IllegalArgumentException("Mapping field '" + path + "' must define 'source'");
        }
        if (type == Type.ARRAY && item != null) {
            for (Map.Entry<String, FieldMapping> entry : item.entrySet()) {
                if (entry.getValue() == null) {
                    throw new IllegalArgumentException(
                            "Mapping item field '" + path + "." + entry.getKey() + "' is missing");
                }
                entry.getValue().validate(path + "." + entry.getKey());
            }
        }
    }
}
