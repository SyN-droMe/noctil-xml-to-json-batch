package com.noctil.xmltojson.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Small, immutable representation of an XML element. It intentionally contains only
 * what the mapping engine needs, so a single fragment can be discarded as soon as it
 * has been written to the output.
 */
public final class XmlNode {

    private final String name;
    private final Map<String, String> attributes;
    private final String text;
    private final List<XmlNode> children;

    public XmlNode(String name, Map<String, String> attributes, String text, List<XmlNode> children) {
        this.name = Objects.requireNonNull(name, "name");
        this.attributes = Collections.unmodifiableMap(new LinkedHashMap<>(
                attributes == null ? Map.of() : attributes));
        this.text = text == null ? "" : text.strip();
        this.children = List.copyOf(children == null ? List.of() : children);
    }

    public String name() {
        return name;
    }

    public Map<String, String> attributes() {
        return attributes;
    }

    public String text() {
        return text;
    }

    public List<XmlNode> children() {
        return children;
    }

    public List<XmlNode> children(String childName) {
        List<XmlNode> matches = new ArrayList<>();
        for (XmlNode child : children) {
            if (child.name.equals(childName)) {
                matches.add(child);
            }
        }
        return matches;
    }

    public Optional<XmlNode> firstChild(String childName) {
        for (XmlNode child : children) {
            if (child.name.equals(childName)) {
                return Optional.of(child);
            }
        }
        return Optional.empty();
    }

    public Optional<String> attribute(String attributeName) {
        return Optional.ofNullable(attributes.get(attributeName));
    }

    @Override
    public String toString() {
        return "XmlNode{name='" + name + "', text='" + text + "', children=" + children.size() + '}';
    }
}
