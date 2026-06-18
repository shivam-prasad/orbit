package dev.orbit.application.service;

import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.BodyType;
import dev.orbit.domain.model.KeyValue;
import dev.orbit.domain.model.PreparedRequest;
import dev.orbit.domain.model.RequestBody;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RequestPreparationService {

    private final EnvironmentVariableResolver variableResolver;

    public RequestPreparationService(EnvironmentVariableResolver variableResolver) {
        this.variableResolver = variableResolver;
    }

    public PreparedRequest prepare(ApiRequest request, Map<String, String> variables) {
        if (request == null) {
            throw new RequestPreparationException("Request is required.");
        }

        String resolvedUrl = variableResolver.resolve(request.url(), variables).trim();
        if (resolvedUrl.isEmpty()) {
            throw new RequestPreparationException("Request URL is required.");
        }

        URI uri = buildUri(resolvedUrl, request.queryParameters(), variables);
        Map<String, String> headers = resolveHeaders(request.headers(), variables);
        RequestBody body = resolveBody(request.body(), variables);

        return new PreparedRequest(request.method(), uri, headers, body);
    }

    private URI buildUri(String resolvedUrl, List<KeyValue> queryParameters, Map<String, String> variables) {
        String query = queryParameters.stream()
                .filter(KeyValue::enabled)
                .filter(parameter -> !parameter.key().isBlank())
                .map(parameter -> encode(variableResolver.resolve(parameter.key(), variables))
                        + "="
                        + encode(variableResolver.resolve(parameter.value(), variables)))
                .reduce((left, right) -> left + "&" + right)
                .orElse("");

        String withQuery = appendQuery(resolvedUrl, query);
        try {
            return URI.create(withQuery);
        } catch (IllegalArgumentException exception) {
            throw new RequestPreparationException("Request URL is invalid: " + withQuery, exception);
        }
    }

    private Map<String, String> resolveHeaders(List<KeyValue> headers, Map<String, String> variables) {
        Map<String, String> resolved = new LinkedHashMap<>();
        headers.stream()
                .filter(KeyValue::enabled)
                .filter(header -> !header.key().isBlank())
                .forEach(header -> resolved.put(
                        variableResolver.resolve(header.key(), variables),
                        variableResolver.resolve(header.value(), variables)
                ));
        return resolved;
    }

    private RequestBody resolveBody(RequestBody body, Map<String, String> variables) {
        if (body.type() == BodyType.JSON || body.type() == BodyType.RAW) {
            return new RequestBody(body.type(), variableResolver.resolve(body.raw(), variables), List.of());
        }

        if (body.type() == BodyType.FORM_DATA || body.type() == BodyType.X_WWW_FORM_URLENCODED) {
            List<KeyValue> fields = body.formData().stream()
                    .filter(KeyValue::enabled)
                    .map(field -> new KeyValue(
                            variableResolver.resolve(field.key(), variables),
                            variableResolver.resolve(field.value(), variables),
                            true
                    ))
                    .toList();
            return new RequestBody(body.type(), "", fields);
        }

        return RequestBody.none();
    }

    private String appendQuery(String url, String query) {
        if (query.isBlank()) {
            return url;
        }

        int fragmentIndex = url.indexOf('#');
        String fragment = fragmentIndex >= 0 ? url.substring(fragmentIndex) : "";
        String base = fragmentIndex >= 0 ? url.substring(0, fragmentIndex) : url;
        String separator = base.contains("?") ? "&" : "?";
        return base + separator + query + fragment;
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
