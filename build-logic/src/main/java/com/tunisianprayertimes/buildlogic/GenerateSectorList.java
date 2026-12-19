package com.tunisianprayertimes.buildlogic;

import groovy.json.JsonGenerator;
import groovy.json.JsonSlurper;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

/**
 * Writes {@code sectors.json}: the sectors (العمادات) of the phone app's place picker, with their names, the
 * names people also use, their centre and their delegation, and nothing of their boundaries. The phone app's
 * {@code neighborhoods.json} and {@code locality-display-names.json} stay the one source, so the TV and the admin
 * app offer the same places as the phone app. Prayer times stay per delegation; the sector names the place.
 */
public abstract class GenerateSectorList extends DefaultTask {

    @InputFile
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract RegularFileProperty getNeighborhoods();

    @InputFile
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract RegularFileProperty getDisplayNames();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @TaskAction
    @SuppressWarnings("unchecked")
    public void generate() throws IOException {
        Map<String, Object> places = (Map<String, Object>) read(getNeighborhoods().get().getAsFile());
        Map<String, Object> displayFile = (Map<String, Object>) read(getDisplayNames().get().getAsFile());
        if (!Integer.valueOf(1).equals(places.get("schemaVersion")) || !Integer.valueOf(1).equals(displayFile.get("schemaVersion"))) {
            throw new GradleException("Unknown place file version: update GenerateSectorList.");
        }
        Map<String, Map<String, Object>> display = new LinkedHashMap<>();
        for (Object row : (List<Object>) displayFile.get("names")) {
            Map<String, Object> name = (Map<String, Object>) row;
            display.put((String) name.get("id"), name);
        }
        List<Map<String, Object>> sectors = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Object row : (List<Object>) places.get("features")) {
            Map<String, Object> feature = (Map<String, Object>) row;
            String id = (String) feature.get("id");
            if (id == null || id.isBlank() || !seen.add(id)) throw new GradleException("Bad or repeated sector id: " + id);
            Map<String, Object> override = display.get(id);
            String name = override != null ? (String) override.get("nameAr") : (String) feature.get("name");
            Set<String> aliases = new LinkedHashSet<>();
            addAll(aliases, (List<Object>) feature.get("aliases"));
            if (override != null) addAll(aliases, (List<Object>) override.get("searchAliases"));
            aliases.remove(name);
            Map<String, Object> sector = new LinkedHashMap<>();
            sector.put("id", id);
            sector.put("name", name);
            sector.put("delegation", ((Number) feature.get("delegationId")).intValue());
            sector.put("lat", round(feature.get("lat")));
            sector.put("lng", round(feature.get("lng")));
            if (!aliases.isEmpty()) sector.put("aliases", new ArrayList<>(aliases));
            sectors.add(sector);
        }
        sectors.sort(Comparator.<Map<String, Object>>comparingInt(s -> (Integer) s.get("delegation"))
            .thenComparing(s -> (String) s.get("name")));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("schemaVersion", 1);
        out.put("source", "android-app/app/src/main/assets/neighborhoods.json and locality-display-names.json");
        out.put("license", "ODbL-1.0, OpenStreetMap contributors; ISIE sector names");
        out.put("sectors", sectors);
        File directory = getOutputDirectory().get().getAsFile();
        Files.createDirectories(directory.toPath());
        // Arabic letters as UTF-8, not escaped: half the size, and readable.
        String json = new JsonGenerator.Options().disableUnicodeEscaping().build().toJson(out);
        Files.writeString(new File(directory, "sectors.json").toPath(), json, StandardCharsets.UTF_8);
    }

    private static Object read(File file) throws IOException {
        return new JsonSlurper().parseText(Files.readString(file.toPath(), StandardCharsets.UTF_8));
    }

    private static void addAll(Set<String> target, List<Object> values) {
        if (values == null) return;
        for (Object value : values) {
            if (value instanceof String text && !text.isBlank()) target.add(text.trim());
        }
    }

    private static BigDecimal round(Object value) {
        return new BigDecimal(value.toString()).setScale(5, RoundingMode.HALF_UP).stripTrailingZeros();
    }
}
