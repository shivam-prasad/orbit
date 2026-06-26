package dev.orbit.infrastructure.security;

import dev.orbit.infrastructure.config.OrbitProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

@Component
public class SidecarAuthenticationFilter extends OncePerRequestFilter {

    public static final String TOKEN_HEADER = "X-Orbit-Sidecar-Token";

    private static final Set<String> ALLOWED_NATIVE_ORIGINS = Set.of(
            "http://localhost:1420",
            "http://127.0.0.1:1420",
            "http://localhost:5173",
            "http://127.0.0.1:5173",
            "http://tauri.localhost",
            "tauri://localhost"
    );

    private final OrbitProperties properties;

    public SidecarAuthenticationFilter(OrbitProperties properties) {
        this.properties = properties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !properties.isSidecarAuthenticationEnabled()
                || !request.getRequestURI().startsWith("/api/")
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (isValidToken(request.getHeader(TOKEN_HEADER))) {
            filterChain.doFilter(request, response);
            return;
        }

        writeUnauthorized(request, response);
    }

    private boolean isValidToken(String providedToken) {
        if (providedToken == null) {
            return false;
        }

        byte[] expected = properties.getSidecarAuthToken().getBytes(StandardCharsets.UTF_8);
        byte[] provided = providedToken.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, provided);
    }

    private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response) throws IOException {
        applyCorsHeaders(request, response);
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"code\":\"unauthorized\",\"message\":\"Orbit sidecar authentication is required.\"}");
    }

    private void applyCorsHeaders(HttpServletRequest request, HttpServletResponse response) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin != null && ALLOWED_NATIVE_ORIGINS.contains(origin)) {
            response.setHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin);
            response.addHeader(HttpHeaders.VARY, HttpHeaders.ORIGIN);
        }
    }
}
