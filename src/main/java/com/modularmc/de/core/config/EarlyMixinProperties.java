package com.modularmc.de.core.config;

import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.NullMarked;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** UTF-8 persistence for the restart-only switches. */
@NullMarked
final class EarlyMixinProperties {

    private static final Logger LOGGER = LogManager.getLogger("Data Energistics Mixin");

    private EarlyMixinProperties() {}

    static ObjectSet<String> load(Path file, ObjectSet<String> rules) {
        Properties properties = new Properties();
        String original;
        try {
            original = read(file);
            properties.load(new StringReader(original));
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.warn("Could not read early Mixin settings from {}. Using defaults and preserving the file.", file, exception);
            return new ObjectOpenHashSet<>();
        }

        Object2BooleanMap<String> overrides = new Object2BooleanOpenHashMap<>();
        ObjectSet<String> disabled = new ObjectOpenHashSet<>();
        boolean knownSettingsOnly = true;
        for (String key : properties.stringPropertyNames()) {
            String name = key;
            if (!rules.contains(name)) {
                // Older keys omitted the normal package prefix.
                name = "normal." + key;
                if (!rules.contains(name)) {
                    LOGGER.warn("Unknown early Mixin setting '{}' in {}", key, file);
                    knownSettingsOnly = false;
                    continue;
                }
                if (properties.containsKey(name)) {
                    continue;
                }
            }

            String value = properties.getProperty(key).trim();
            if (value.equalsIgnoreCase("false")) {
                overrides.put(name, false);
                disabled.add(name);
            } else if (value.equalsIgnoreCase("true")) {
                overrides.put(name, true);
            } else {
                LOGGER.warn("Invalid early Mixin value for '{}' in {}. Using the default.", key, file);
                knownSettingsOnly = false;
            }
        }

        // Preserve the original text if it has settings this build cannot interpret.
        if (knownSettingsOnly) {
            String updated = render(rules, overrides);
            if (!original.equals(updated)) {
                try {
                    write(file, updated);
                } catch (IOException exception) {
                    LOGGER.warn("Could not update early Mixin settings in {}", file, exception);
                }
            }
        }
        return disabled;
    }

    private static String read(Path file) throws IOException {
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (text.startsWith("\uFEFF")) {
                throw new IOException("Early Mixin settings must use UTF-8 without BOM");
            }
            return text;
        } catch (NoSuchFileException missing) {
            return "";
        }
    }

    private static String render(ObjectSet<String> rules, Object2BooleanMap<String> overrides) {
        ObjectArrayList<String> names = new ObjectArrayList<>(rules);
        names.sort(String::compareTo);
        StringBuilder text = new StringBuilder("# Data Energistics early Mixin settings. Changes require a full restart.\n")
                .append("# Disabling a package disables all Mixins within it. Only an explicit false disables a switch.\n")
                .append("# Available settings\n");
        for (String name : names) {
            text.append("# ").append(name).append("=true (default)\n");
        }
        text.append("#\n# User overrides\n");
        for (String name : names) {
            if (overrides.containsKey(name)) {
                text.append(name).append('=').append(overrides.getBoolean(name)).append('\n');
            }
        }
        return text.toString();
    }

    private static void write(Path file, String text) throws IOException {
        Path directory = Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(directory, file.getFileName() + "-", ".tmp");
        try {
            Files.writeString(temporary, text, StandardCharsets.UTF_8);
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
