package kz.cleaning.ais.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

@Component
public class NoStoreHeaderFilter extends OncePerRequestFilter {

    private static final Set<String> NO_STORE_PATHS = Set.of(
            "/manager", "/manager.html",
            "/cleaner", "/cleaner.html",
            "/login", "/login.html"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean api = path != null && (path.equals("/api") || path.startsWith("/api/"));
        boolean protectedPage = path != null && NO_STORE_PATHS.contains(path);
        if (api || protectedPage) {
            response.setHeader("Cache-Control", "no-store");
            response.setHeader("Pragma", "no-cache");
        }
        filterChain.doFilter(request, response);
    }
}
