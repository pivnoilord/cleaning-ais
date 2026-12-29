package kz.cleaning.ais.auth;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
public class AuthController {

    @GetMapping("/api/auth/csrf")
    public ResponseEntity<Void> csrf(CsrfToken csrfToken) {
        // Accessing the token ensures CookieCsrfTokenRepository generates and sets the cookie.
        csrfToken.getToken();
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @GetMapping("/api/me")
    public ResponseEntity<Map<String, Object>> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof DatabaseUserDetailsService.AppUserDetails principal)) {
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("error", "Требуется аутентификация");
            return ResponseEntity.status(401)
                    .cacheControl(CacheControl.noStore())
                    .body(error);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", principal.getId());
        body.put("login", principal.getLogin());
        body.put("fullName", principal.getFullName());
        body.put("role", principal.getRole());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(body);
    }
}
