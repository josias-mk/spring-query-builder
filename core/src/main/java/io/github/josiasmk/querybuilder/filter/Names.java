package io.github.josiasmk.querybuilder.filter;

public final class Names {

    private Names() {}

    public static String of(String dotPath) {
        StringBuilder name = new StringBuilder();
        for (char c : dotPath.toCharArray()) {
            if (c == '.') {
                name.append('_');
            } else if (Character.isUpperCase(c)) {
                if (!name.isEmpty() && name.charAt(name.length() - 1) != '_') {
                    name.append('_');
                }
                name.append(Character.toLowerCase(c));
            } else {
                name.append(c);
            }
        }
        return name.toString();
    }

    public static String property(String urlName) {
        StringBuilder property = new StringBuilder();
        boolean upper = false;
        for (char c : urlName.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else {
                property.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return property.toString();
    }
}
