package dev.orbit.interfaces.rest;

import dev.orbit.domain.model.ApiRequest;
import dev.orbit.infrastructure.curl.CurlCommandExporter;
import dev.orbit.infrastructure.curl.CurlCommandParser;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/curl")
public class CurlController {

    private final CurlCommandParser parser;
    private final CurlCommandExporter exporter;

    public CurlController(CurlCommandParser parser, CurlCommandExporter exporter) {
        this.parser = parser;
        this.exporter = exporter;
    }

    @PostMapping("/import")
    public ApiRequest importCurl(@RequestBody ImportCurlRequest request) {
        return parser.parse(request.command());
    }

    @PostMapping("/export")
    public ExportCurlResponse exportCurl(@RequestBody ApiRequest request) {
        return new ExportCurlResponse(exporter.export(request));
    }

    public record ImportCurlRequest(String command) {
    }

    public record ExportCurlResponse(String command) {
    }
}
