package dev.orbit.application.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EnvironmentVariableResolver {

    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_.-]+)\\s*}}");

    public String resolve(String input, Map<String, String> variables) {
        if (input == null || input.isEmpty()) {
            return "";
        }

        Map<String, String> safeVariables = variables == null ? Map.of() : variables;
        Matcher matcher = VARIABLE_PATTERN.matcher(input);
        StringBuffer output = new StringBuffer();
        LinkedHashSet<String> missing = new LinkedHashSet<>();

        while (matcher.find()) {
            String name = matcher.group(1);
            String value = safeVariables.get(name);
            if (value == null) {
                missing.add(name);
                continue;
            }
            matcher.appendReplacement(output, Matcher.quoteReplacement(value));
        }

        if (!missing.isEmpty()) {
            throw new MissingVariableException(new ArrayList<>(missing));
        }

        matcher.appendTail(output);
        return output.toString();
    }

    public List<String> findVariableNames(String input) {
        if (input == null || input.isEmpty()) {
            return List.of();
        }
        Matcher matcher = VARIABLE_PATTERN.matcher(input);
        LinkedHashSet<String> names = new LinkedHashSet<>();
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return List.copyOf(names);
    }
}
