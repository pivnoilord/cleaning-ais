package kz.cleaning.ais.config;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import java.net.URI;

@Controller
public class PageController {

    @GetMapping("/login")
    public ResponseEntity<Void> loginPage() {
        return ResponseEntity.status(302)
                .location(URI.create("/login.html"))
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @GetMapping("/manager")
    public ResponseEntity<Void> managerPage() {
        return ResponseEntity.status(302)
                .location(URI.create("/manager.html"))
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @GetMapping("/cleaner")
    public ResponseEntity<Void> cleanerPage() {
        return ResponseEntity.status(302)
                .location(URI.create("/cleaner.html"))
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @GetMapping("/")
    public ResponseEntity<Void> root() {
        return ResponseEntity.status(302)
                .location(URI.create("/login"))
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
