package classroom;

final class Json {
    private Json() {}

    static String text(String input) {
        StringBuilder out = new StringBuilder("\"");
        input.codePoints().forEach(c -> {
            if (c == '"' || c == '\\') {
                out.append('\\').appendCodePoint(c);
            } else if (c < 32 || c == 0x2028 || c == 0x2029 || c == '<' || c == '>') {
                out.append(String.format("\\u%04x", c));
            } else {
                out.appendCodePoint(c);
            }
        });
        return out.append('"').toString();
    }
}
