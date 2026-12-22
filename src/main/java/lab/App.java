package lab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController
public class App {
    static final String VERSION = "v2";

    public static void main(String[] args) {
        SpringApplication.run(App.class, args);
    }

    @GetMapping("/version")
    String version() {
        return VERSION;
    }

    @GetMapping("/health")
    ResponseEntity<String> health() {
        if ("false".equalsIgnoreCase(System.getenv("LAB_READY"))) {
            return ResponseEntity.status(503).body("NOT READY");
        }
        return ResponseEntity.ok("UP");
    }
}
