package com.noctil.xmltojson.mapping;

import java.util.Locale;

/**
 * Supported value transformations in the external mapping file.
 */
public enum Transform {
    NONE,
    UPPERCASE,
    LOWERCASE,
    TRIM;

    public String apply(String value) {
        if (value == null) {
            return null;
        }
        return switch (this) {
            case NONE -> value;
            case UPPERCASE -> value.toUpperCase(Locale.ROOT);
            case LOWERCASE -> value.toLowerCase(Locale.ROOT);
            case TRIM -> value.strip();
        };
    }
}
