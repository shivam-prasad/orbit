package dev.orbit.infrastructure.http;

import dev.orbit.domain.model.BodyType;
import dev.orbit.domain.model.HttpResponseData;
import dev.orbit.domain.model.HttpVerb;
import dev.orbit.domain.model.KeyValue;
import dev.orbit.domain.model.PreparedRequest;
import dev.orbit.domain.model.RequestBody;
import dev.orbit.domain.port.HttpTransport;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class JdkHttpTransport implements HttpTransport {

    private final HttpClient httpClient;
    private final Duration requestTimeout;

    public JdkHttpTransport(HttpClient httpClient, Duration requestTimeout) {
        this.httpClient = httpClient;
        this.requestTimeout = requestTimeout;
    }

    @Override
    public HttpResponseData execute(PreparedRequest request) throws IOException, InterruptedException {
        HttpRequest httpRequest = buildRequest(request);
        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        String body = response.body() == null ? "" : response.body();
        return new HttpResponseData(
                response.statusCode(),
                response.headers().map(),
                body,
                body.getBytes(StandardCharsets.UTF_8).length
        );
    }

    private HttpRequest buildRequest(PreparedRequest request) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(request.uri())
                .timeout(requestTimeout);

        request.headers().forEach(builder::header);

        BodyPublisherAndContentType body = bodyPublisher(request.body());
        if (body.contentType() != null && !hasHeader(request, "content-type")) {
            builder.header("Content-Type", body.contentType());
        }

        if (request.method() == HttpVerb.GET || (request.method() == HttpVerb.DELETE && request.body().type() == BodyType.NONE)) {
            builder.method(request.method().name(), HttpRequest.BodyPublishers.noBody());
            return builder.build();
        }

        builder.method(request.method().name(), body.publisher());
        return builder.build();
    }

    private boolean hasHeader(PreparedRequest request, String headerName) {
        return request.headers().keySet().stream()
                .map(value -> value.toLowerCase(Locale.ROOT))
                .anyMatch(value -> value.equals(headerName));
    }

    private BodyPublisherAndContentType bodyPublisher(RequestBody body) {
        return switch (body.type()) {
            case JSON -> new BodyPublisherAndContentType(
                    HttpRequest.BodyPublishers.ofString(body.raw(), StandardCharsets.UTF_8),
                    "application/json; charset=utf-8"
            );
            case RAW -> new BodyPublisherAndContentType(
                    HttpRequest.BodyPublishers.ofString(body.raw(), StandardCharsets.UTF_8),
                    "text/plain; charset=utf-8"
            );
            case X_WWW_FORM_URLENCODED -> new BodyPublisherAndContentType(
                    HttpRequest.BodyPublishers.ofString(encodeForm(body.formData()), StandardCharsets.UTF_8),
                    "application/x-www-form-urlencoded; charset=utf-8"
            );
            case FORM_DATA -> multipartPublisher(body.formData());
            case NONE -> new BodyPublisherAndContentType(HttpRequest.BodyPublishers.noBody(), null);
        };
    }

    private BodyPublisherAndContentType multipartPublisher(List<KeyValue> fields) {
        String boundary = "----OrbitBoundary" + UUID.randomUUID().toString().replace("-", "");
        StringBuilder body = new StringBuilder();
        for (KeyValue field : fields) {
            if (!field.enabled() || field.key().isBlank()) {
                continue;
            }
            body.append("--").append(boundary).append("\r\n")
                    .append("Content-Disposition: form-data; name=\"")
                    .append(escapeMultipartName(field.key()))
                    .append("\"\r\n\r\n")
                    .append(field.value())
                    .append("\r\n");
        }
        body.append("--").append(boundary).append("--\r\n");

        return new BodyPublisherAndContentType(
                HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8),
                "multipart/form-data; boundary=" + boundary
        );
    }

    private String encodeForm(List<KeyValue> fields) {
        return fields.stream()
                .filter(KeyValue::enabled)
                .filter(field -> !field.key().isBlank())
                .map(field -> encode(field.key()) + "=" + encode(field.value()))
                .reduce((left, right) -> left + "&" + right)
                .orElse("");
    }

    private String encode(String value) {
        try {
            return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException exception) {
            throw new IllegalStateException("UTF-8 should always be available.", exception);
        }
    }

    private String escapeMultipartName(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private record BodyPublisherAndContentType(HttpRequest.BodyPublisher publisher, String contentType) {
    }
}
