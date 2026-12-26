package com.modularmc.de.core.config;

import net.neoforged.fml.loading.FMLPaths;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.modularmc.de.DataEnergistics;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.regex.Pattern;

/** Per-Mixin switches loaded before the mod entrypoint. Changes take effect on restart. */
@NullMarked
public final class DEEarlyConfig {

    private static final Logger LOGGER = LogManager.getLogger("Data Energistics Mixin");
    private static final String DESCRIPTOR = "/" + DataEnergistics.MOD_ID + ".mixins.json";
    private static final String[] SECTIONS = { "mixins", "client", "server" };
    private static final Pattern QUALIFIED_NAME = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*");

    private final String mixinPrefix;
    private final ObjectSet<String> disabledRules;

    private DEEarlyConfig(String mixinPrefix, ObjectSet<String> disabledRules) {
        this.mixinPrefix = mixinPrefix;
        this.disabledRules = disabledRules;
    }

    public static DEEarlyConfig load() {
        JsonObject descriptor = readDescriptor();
        String mixinPackage = readName(descriptor.get("package"), "package");
        ObjectSet<String> rules = new ObjectOpenHashSet<>();
        for (String section : SECTIONS) {
            if (descriptor.has(section)) {
                for (JsonElement entry : descriptor.getAsJsonArray(section)) {
                    addRules(rules, readName(entry, section));
                }
            }
        }
        Path configFile = FMLPaths.CONFIGDIR.get().resolve(DataEnergistics.MOD_ID).resolve(DataEnergistics.MOD_ID + "-early.properties");
        ObjectSet<String> disabledRules = EarlyMixinProperties.load(configFile, rules);
        LOGGER.info("Loaded {} early Mixin switches ({} disabled) from {}", rules.size(), disabledRules.size(), configFile);
        return new DEEarlyConfig(mixinPackage + ".", disabledRules);
    }

    /** A disabled package takes precedence over a switch for an individual Mixin. */
    public boolean isEnabled(String mixinClassName) {
        if (disabledRules.isEmpty() || !mixinClassName.startsWith(mixinPrefix)) {
            return true;
        }
        String name = mixinClassName.substring(mixinPrefix.length());
        for (int end = name.indexOf('.'); end >= 0; end = name.indexOf('.', end + 1)) {
            if (disabledRules.contains(name.substring(0, end))) {
                return false;
            }
        }
        return !disabledRules.contains(name);
    }

    private static JsonObject readDescriptor() {
        try (var stream = DEEarlyConfig.class.getResourceAsStream(DESCRIPTOR)) {
            if (stream == null) {
                throw new IllegalStateException("Missing bundled Mixin configuration " + DESCRIPTOR);
            }
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read bundled Mixin configuration " + DESCRIPTOR, exception);
        }
    }

    private static String readName(@Nullable JsonElement entry, String section) {
        if (entry == null || !entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Expected a name in '" + section + "' of " + DESCRIPTOR);
        }
        String name = entry.getAsString();
        if (!QUALIFIED_NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid name '" + name + "' in '" + section + "' of " + DESCRIPTOR);
        }
        return name;
    }

    private static void addRules(ObjectSet<String> rules, String mixin) {
        for (int end = mixin.indexOf('.'); end >= 0; end = mixin.indexOf('.', end + 1)) {
            rules.add(mixin.substring(0, end));
        }
        rules.add(mixin);
    }
}
