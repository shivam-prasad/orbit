package dev.orbit.domain.port;

import dev.orbit.domain.model.HttpResponseData;
import dev.orbit.domain.model.PreparedRequest;

import java.io.IOException;

public interface HttpTransport {

    HttpResponseData execute(PreparedRequest request) throws IOException, InterruptedException;
}
