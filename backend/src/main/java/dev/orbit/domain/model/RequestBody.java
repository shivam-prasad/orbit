package dev.orbit.domain.model;

import java.util.List;

public record RequestBody(BodyType type, String raw, List<KeyValue> formData) {

    public RequestBody {
        type = type == null ? BodyType.NONE : type;
        raw = raw == null ? "" : raw;
        formData = formData == null ? List.of() : List.copyOf(formData);
    }

    public static RequestBody none() {
        return new RequestBody(BodyType.NONE, "", List.of());
    }

    public static RequestBody json(String raw) {
        return new RequestBody(BodyType.JSON, raw, List.of());
    }

    public static RequestBody raw(String raw) {
        return new RequestBody(BodyType.RAW, raw, List.of());
    }

    public static RequestBody formData(List<KeyValue> fields) {
        return new RequestBody(BodyType.FORM_DATA, "", fields);
    }

    public static RequestBody urlEncoded(List<KeyValue> fields) {
        return new RequestBody(BodyType.X_WWW_FORM_URLENCODED, "", fields);
    }
}
