package net.picklejar.epos.common.catalog.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class MetalCatalogTest {
    private static MetalCatalog metal(String names) {
        return MetalCatalog.fromJson("adamant", JsonParser.parseString("{ \"kind\": \"hard\", " + names
                + "\"tool\": { \"tier\": \"iron\", \"speed\": 6, \"durability\": 250, \"damage\": 2 }, \"blows\": 10, \"mail\": 1 }").getAsJsonObject(), true);
    }

    @Test
    void englishStandsInForMissingUkrainian() {
        MetalCatalog metal = metal("\"names\": { \"en_us\": \"Adamant\" }, ");
        for (MetalCatalog.Part part : metal.parts()) {
            assertEquals(metal.englishName(part), metal.ukrainianName(part));
        }
        assertEquals("Adamant Plate", metal.ukrainianName(MetalCatalog.PLATE));
    }

    @Test
    void ukrainianFormsFollowTheNoun() {
        MetalCatalog forms = metal("\"names\": { \"en_us\": \"Steel\", \"uk_ua\": [\"Сталевий\", \"Сталева\", \"Сталеве\", \"Сталеві\"] }, ");
        assertEquals("Сталева пластина", forms.ukrainianName(MetalCatalog.PLATE));
        MetalCatalog single = metal("\"names\": { \"en_us\": \"Billon\", \"uk_ua\": [\"білону\"] }, ");
        assertEquals("Пластина білону", single.ukrainianName(MetalCatalog.PLATE));
    }

    @Test
    void missingEnglishNamesTheMetal() {
        for (String names : new String[] {"", "\"names\": {}, "}) {
            String message = assertThrows(IllegalStateException.class, () -> metal(names)).getMessage();
            assertTrue(message.contains("adamant") && message.contains("en_us"), message);
        }
    }
}
