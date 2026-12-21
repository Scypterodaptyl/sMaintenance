package com.scypter.smaintenance.core.lang;

import com.scypter.smaintenance.core.config.FlatConfig;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class LangParityTest {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{[a-z_]+}");

    private static Map<String, String> load(String code) throws Exception {
        return FlatConfig.read(LangParityTest.class.getResourceAsStream("/lang/" + code + ".yml")).strings();
    }

    private static TreeSet<String> placeholders(String text) {
        TreeSet<String> out = new TreeSet<String>();
        Matcher m = PLACEHOLDER.matcher(text);
        while (m.find()) out.add(m.group());
        return out;
    }

    @Test void sameKeysAndPlaceholders() throws Exception {
        Map<String, String> ru = load("ru");
        Map<String, String> en = load("en");
        assertEquals(new TreeSet<String>(ru.keySet()), new TreeSet<String>(en.keySet()));
        for (String key : ru.keySet()) {
            assertEquals(placeholders(ru.get(key)), placeholders(en.get(key)), key);
            assertFalse(Pattern.compile("[а-яА-ЯёЁ]").matcher(en.get(key)).find(), "Russian text in en: " + key);
        }
    }
}
