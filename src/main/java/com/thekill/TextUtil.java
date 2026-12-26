package com.thekill;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public class TextUtil {
    public static Component parse(String text) {
        if (text == null) return Component.empty();
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }

    public static Component parseWithPrefix(String prefix, String text) {
        return parse(prefix).append(parse(text));
    }

    public static Component gradient(String text, NamedTextColor c1, NamedTextColor c2) {
        return gradient(text, c1, c2, false);
    }

    public static Component gradient(String text, NamedTextColor c1, NamedTextColor c2, boolean bold) {
        if (text == null) return Component.empty();
        String cleanText = PlainTextComponentSerializer.plainText().serialize(parse(text));
        
        Component result = Component.empty();
        for (int i = 0; i < cleanText.length(); i++) {
            NamedTextColor color = (i % 2 == 0) ? c1 : c2;
            Component charComp = Component.text(String.valueOf(cleanText.charAt(i))).color(color);
            if (bold) charComp = charComp.decorate(TextDecoration.BOLD);
            result = result.append(charComp);
        }
        return result;
    }
}