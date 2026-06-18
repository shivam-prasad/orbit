package dev.orbit.infrastructure.curl;

import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.BodyType;
import dev.orbit.domain.model.HttpVerb;
import dev.orbit.domain.model.KeyValue;
import dev.orbit.domain.model.RequestBody;
import dev.orbit.domain.port.IdGenerator;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CurlCommandParser {

    private final IdGenerator idGenerator;

    public CurlCommandParser(IdGenerator idGenerator) {
        this.idGenerator = idGenerator;
    }

    public ApiRequest parse(String command) {
        List<String> tokens = tokenize(command);
        if (tokens.isEmpty() || !"curl".equals(tokens.get(0))) {
            throw new CurlParseException("cURL command must start with 'curl'.");
        }

        HttpVerb method = HttpVerb.GET;
        String url = "";
        List<KeyValue> headers = new ArrayList<>();
        List<KeyValue> queryParameters = new ArrayList<>();
        List<KeyValue> formData = new ArrayList<>();
        String data = "";

        for (int index = 1; index < tokens.size(); index++) {
            String token = tokens.get(index);
            switch (token) {
                case "-X", "--request" -> method = parseMethod(next(tokens, ++index, token));
                case "-H", "--header" -> headers.add(parseHeader(next(tokens, ++index, token)));
                case "-d", "--data", "--data-raw", "--data-binary", "--data-ascii", "--data-urlencode" -> {
                    data = next(tokens, ++index, token);
                    if (method == HttpVerb.GET) {
                        method = HttpVerb.POST;
                    }
                }
                case "-F", "--form", "--form-string" -> {
                    formData.add(parseFormField(next(tokens, ++index, token)));
                    if (method == HttpVerb.GET) {
                        method = HttpVerb.POST;
                    }
                }
                case "--url" -> url = next(tokens, ++index, token);
                default -> {
                    if (token.startsWith("-X") && token.length() > 2) {
                        method = parseMethod(token.substring(2));
                    } else if (!token.startsWith("-")) {
                        url = token;
                    }
                }
            }
        }

        ParsedUrl parsedUrl = splitUrl(url);
        queryParameters.addAll(parsedUrl.queryParameters());
        RequestBody body = formData.isEmpty() ? buildBody(data, headers) : RequestBody.formData(formData);
        Instant now = Instant.now();

        return new ApiRequest(
                idGenerator.newId("req"),
                defaultName(method, parsedUrl.url()),
                method,
                parsedUrl.url(),
                headers,
                queryParameters,
                body,
                "",
                now,
                now
        );
    }

    private List<String> tokenize(String command) {
        if (command == null || command.isBlank()) {
            return List.of();
        }

        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;
        boolean escaping = false;

        for (int index = 0; index < command.length(); index++) {
            char character = command.charAt(index);

            if (escaping) {
                current.append(character);
                escaping = false;
                continue;
            }

            if (character == '\\' && !inSingleQuote) {
                escaping = true;
                continue;
            }

            if (character == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote;
                continue;
            }

            if (character == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote;
                continue;
            }

            if (Character.isWhitespace(character) && !inSingleQuote && !inDoubleQuote) {
                if (!current.isEmpty()) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
                continue;
            }

            current.append(character);
        }

        if (escaping || inSingleQuote || inDoubleQuote) {
            throw new CurlParseException("cURL command contains an unfinished escape or quote.");
        }

        if (!current.isEmpty()) {
            tokens.add(current.toString());
        }

        return tokens;
    }

    private String next(List<String> tokens, int index, String option) {
        if (index >= tokens.size()) {
            throw new CurlParseException("Missing value for " + option + ".");
        }
        return tokens.get(index);
    }

    private HttpVerb parseMethod(String value) {
        try {
            return HttpVerb.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new CurlParseException("Unsupported HTTP method in cURL: " + value, exception);
        }
    }

    private KeyValue parseHeader(String value) {
        int separatorIndex = value.indexOf(':');
        if (separatorIndex < 0) {
            throw new CurlParseException("Header must use 'Name: value' syntax.");
        }
        return KeyValue.enabled(
                value.substring(0, separatorIndex).trim(),
                value.substring(separatorIndex + 1).trim()
        );
    }

    private KeyValue parseFormField(String value) {
        String[] parts = value.split("=", 2);
        return KeyValue.enabled(parts[0].trim(), parts.length > 1 ? parts[1] : "");
    }

    private RequestBody buildBody(String data, List<KeyValue> headers) {
        if (data.isEmpty()) {
            return RequestBody.none();
        }

        String contentType = headers.stream()
                .filter(header -> header.key().equalsIgnoreCase("content-type"))
                .map(KeyValue::value)
                .findFirst()
                .orElse("");

        if (contentType.toLowerCase(Locale.ROOT).contains("application/x-www-form-urlencoded")) {
            return RequestBody.urlEncoded(parseFormFields(data));
        }

        if (contentType.toLowerCase(Locale.ROOT).contains("application/json")
                || data.trim().startsWith("{")
                || data.trim().startsWith("[")) {
            return RequestBody.json(data);
        }

        return new RequestBody(BodyType.RAW, data, List.of());
    }

    private List<KeyValue> parseFormFields(String data) {
        if (data.isBlank()) {
            return List.of();
        }

        List<KeyValue> fields = new ArrayList<>();
        for (String pair : data.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = decode(parts[0]);
            String value = parts.length > 1 ? decode(parts[1]) : "";
            fields.add(KeyValue.enabled(key, value));
        }
        return fields;
    }

    private ParsedUrl splitUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new CurlParseException("cURL command is missing a URL.");
        }

        int fragmentIndex = url.indexOf('#');
        String fragment = fragmentIndex >= 0 ? url.substring(fragmentIndex) : "";
        String withoutFragment = fragmentIndex >= 0 ? url.substring(0, fragmentIndex) : url;
        String normalizedUrl = withoutFragment;
        String rawQuery = "";

        int queryIndex = withoutFragment.indexOf('?');
        if (queryIndex >= 0) {
            rawQuery = withoutFragment.substring(queryIndex + 1);
            normalizedUrl = withoutFragment.substring(0, queryIndex);
        }

        return new ParsedUrl(normalizedUrl + fragment, parseQuery(rawQuery));
    }

    private List<KeyValue> parseQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return List.of();
        }

        List<KeyValue> parameters = new ArrayList<>();
        for (String pair : rawQuery.split("&")) {
            String[] parts = pair.split("=", 2);
            parameters.add(KeyValue.enabled(
                    decode(parts[0]),
                    parts.length > 1 ? decode(parts[1]) : ""
            ));
        }
        return parameters;
    }

    private String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private String defaultName(HttpVerb method, String url) {
        return method.name() + " " + url;
    }

    private record ParsedUrl(String url, List<KeyValue> queryParameters) {
    }
}
