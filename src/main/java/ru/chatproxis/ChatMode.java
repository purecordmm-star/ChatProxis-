package ru.chatproxis;
public enum ChatMode {
    LOCAL, GLOBAL;
    public static ChatMode parse(String value, ChatMode fallback) {
        if (value == null) return fallback;
        return switch (value.toLowerCase(java.util.Locale.ROOT)) {
            case "local", "l" -> LOCAL;
            case "global", "g" -> GLOBAL;
            default -> fallback;
        };
    }
}