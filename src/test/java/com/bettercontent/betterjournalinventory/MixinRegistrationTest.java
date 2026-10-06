package com.bettercontent.betterjournalinventory;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every mixin class in the mixin package must be registered in
 * {@code better_journal_inventory.mixins.json}, and vice versa. An unregistered
 * mixin fails at class-load time in-game ("accessor mixin missing..."), far
 * from the edit that caused it — this test turns that whole defect class into a
 * local unit failure.
 */
class MixinRegistrationTest {
    private static Path mixinSources() {
        Path root = Path.of("src/main/java/com/bettercontent/betterjournalinventory/mixin");
        assertTrue(Files.isDirectory(root), "mixin source directory not found at " + root.toAbsolutePath());
        return root;
    }

    @Test
    void everyMixinClassIsRegistered() throws IOException {
        Set<String> sources = new HashSet<>();
        try (Stream<Path> files = Files.list(mixinSources())) {
            files.filter(p -> p.getFileName().toString().endsWith(".java"))
                .forEach(p -> sources.add(p.getFileName().toString().replace(".java", "")));
        }
        Set<String> registered = new HashSet<>(registered());
        assertEquals(sources, registered,
            "mixin sources and mixins.json registrations must match exactly");
    }

    @Test
    void registrationHasNoDuplicates() {
        List<String> all = new ArrayList<>(registered());
        assertEquals(all.size(), new HashSet<>(all).size(), "duplicate mixin registrations");
    }

    private static List<String> registered() {
        Path config = Path.of("src/main/resources/better_journal_inventory.mixins.json");
        assertTrue(Files.isRegularFile(config), "mixins.json not found at " + config.toAbsolutePath());
        try {
            JsonObject json = JsonParser.parseString(Files.readString(config)).getAsJsonObject();
            List<String> names = new ArrayList<>();
            for (String section : List.of("mixins", "client", "server")) {
                if (!json.has(section)) continue;
                json.getAsJsonArray(section).forEach(element -> names.add(element.getAsString()));
            }
            return names;
        } catch (IOException e) {
            throw new AssertionError("cannot read mixins.json", e);
        }
    }
}