package de.linbei.macro;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.linbei.macro.feature.Feature;
import de.linbei.macro.feature.Num;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

/** Texts with names built at run time can't be found by searching the code, so check them here. */
class LangTest {
    private static JsonObject load(String lang) throws Exception {
        try (var in = new InputStreamReader(Objects.requireNonNull(
                LangTest.class.getResourceAsStream("/assets/client_utilities/lang/" + lang + ".json")), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    @Test
    void bothLanguagesHaveTheSameKeys() throws Exception {
        assertEquals(load("en_us").keySet(), load("zh_cn").keySet());
    }

    @Test
    void everyFeatureNumberAndPageHasTexts() throws Exception {
        JsonObject en = load("en_us");
        for (Feature f : Feature.values()) {
            assertTrue(en.has(f.titleKey()), f.titleKey());
            assertTrue(en.has(f.descKey()), f.descKey());
        }
        for (Num n : Num.values()) {
            // Positions are only set by dragging.
            if (n.name().matches("(NOTICE|LIST|STATS)_(X|Y|RIGHT)")) continue;
            assertTrue(en.has(n.titleKey()), n.titleKey());
        }
        for (String p : new String[]{"macro", "mining", "skyblock", "chat", "notice", "hud", "view", "system"}) {
            assertTrue(en.has("macro_mod.page." + p), p);
        }
    }
}
