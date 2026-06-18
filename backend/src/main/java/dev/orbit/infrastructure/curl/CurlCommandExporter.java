package dev.orbit.infrastructure.curl;

import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.BodyType;
import dev.orbit.domain.model.KeyValue;
import dev.orbit.domain.model.RequestBody;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class CurlCommandExporter {

    public String export(ApiRequest request) {
        StringBuilder command = new StringBuilder("curl");
        command.append(" --request ").append(request.method().name());
        command.append(" ").append(quote(urlWithQuery(request)));

        request.headers().stream()
                .filter(KeyValue::enabled)
                .filter(header -> !header.key().isBlank())
                .forEach(header -> command
                        .append(" --header ")
                        .append(quote(header.key() + ": " + header.value())));

        appendBody(command, request.body());
        return command.toString();
    }

    private String urlWithQuery(ApiRequest request) {
        String query = request.queryParameters().stream()
                .filter(KeyValue::enabled)
                .filter(parameter -> !parameter.key().isBlank())
                .map(parameter -> encode(parameter.key()) + "=" + encode(parameter.value()))
                .reduce((left, right) -> left + "&" + right)
                .orElse("");

        if (query.isBlank()) {
            return request.url();
        }

        int fragmentIndex = request.url().indexOf('#');
        String fragment = fragmentIndex >= 0 ? request.url().substring(fragmentIndex) : "";
        String base = fragmentIndex >= 0 ? request.url().substring(0, fragmentIndex) : request.url();
        return base + (base.contains("?") ? "&" : "?") + query + fragment;
    }

    private void appendBody(StringBuilder command, RequestBody body) {
        if (body.type() == BodyType.NONE) {
            return;
        }

        if (body.type() == BodyType.JSON || body.type() == BodyType.RAW) {
            command.append(" --data-raw ").append(quote(body.raw()));
            return;
        }

        if (body.type() == BodyType.X_WWW_FORM_URLENCODED) {
            String form = body.formData().stream()
                    .filter(KeyValue::enabled)
                    .filter(field -> !field.key().isBlank())
                    .map(field -> encode(field.key()) + "=" + encode(field.value()))
                    .reduce((left, right) -> left + "&" + right)
                    .orElse("");
            command.append(" --data-raw ").append(quote(form));
            return;
        }

        if (body.type() == BodyType.FORM_DATA) {
            body.formData().stream()
                    .filter(KeyValue::enabled)
                    .filter(field -> !field.key().isBlank())
                    .forEach(field -> command.append(" --form ").append(quote(field.key() + "=" + field.value())));
        }
    }

    private String quote(String value) {
        return "'" + (value == null ? "" : value).replace("'", "'\\''") + "'";
    }

    private String encode(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8.name())
                    .replace("+", "%20");
        } catch (UnsupportedEncodingException exception) {
            throw new IllegalStateException("UTF-8 should always be available.", exception);
        }
    }
}
