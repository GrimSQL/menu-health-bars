package com.menuhealthbars;

import java.util.regex.Pattern;

final class MenuText
{
    static final String FADED_ACTION = "<col=bcb5aa>";
    static final String FADED_TARGET = "<col=c4b96c>";
    private static final Pattern COLORS = Pattern.compile("</?col(?:=[0-9a-f]+)?>", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEVEL = Pattern.compile(
        " *(?:<col=[0-9a-f]+> *)?\\(level-\\d+\\)(?:</col>)?(?=(?: *<img=\\d+>)* *$)",
        Pattern.CASE_INSENSITIVE);

    private MenuText() {}

    static String hideLevel(String target)
    {
        return LEVEL.matcher(target).replaceFirst("");
    }

    static String fade(String text, String color)
    {
        return color + COLORS.matcher(text).replaceAll("") + "</col>";
    }
}
