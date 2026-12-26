package com.en001.bulwark.visual;

import com.en001.bulwark.shape.PerkAbility;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerkLooksTest {
    private static final Path TYPES = Path.of("src/main/resources/data/create_bulwark/bulwark/shield_type");
    private static final Path LOOKS = Path.of("src/main/resources/assets/create_bulwark/create_bulwark/identity");

    @Test
    void everyPerkHasItsOwnLook() throws IOException {
        for (String shape : List.of("dome", "bubble", "hull_skin")) {
            Set<String> abilities = new TreeSet<>(), shown = new TreeSet<>();
            for (JsonElement e : array(TYPES.resolve(shape + ".json"), "perks")) {
                JsonObject o = e.getAsJsonObject();
                abilities.add(o.has("ability") ? o.get("ability").getAsString() : "rebound");
            }
            abilities.remove(PerkAbility.SILENT.id());
            for (JsonElement e : array(LOOKS.resolve(shape + ".json"), "layers")) {
                JsonObject o = e.getAsJsonObject();
                String id = o.has("id") ? o.get("id").getAsString() : "";
                if (!id.startsWith("perk_")) {
                    continue;
                }
                PerkAbility ability = PerkAbility.parse(id.substring(5));
                Expr when = Expr.parse(o.get("visible_when").getAsString());
                for (PerkAbility other : PerkAbility.values()) {
                    double[] vars = new double[Expr.VARIABLES.size()];
                    vars[Expr.var("perk")] = other.ordinal();
                    vars[Expr.var("perk_level")] = 1;
                    assertEquals(other == ability, when.eval(vars) != 0, shape + " " + id + " with " + other);
                    if (other == ability) {
                        assertTrue(Expr.parse(o.get("opacity").getAsString()).eval(vars) >= 0.15, id + " can be seen at work");
                    }
                }
                shown.add(ability.id());
            }
            assertEquals(abilities, shown, shape);
        }
    }

    private static JsonArray array(Path file, String key) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray(key);
    }
}
