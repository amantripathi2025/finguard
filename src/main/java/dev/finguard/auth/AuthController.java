package dev.finguard.auth;

import dev.finguard.user.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public String register(@Valid @RequestBody RegisterRequest req) {
        User user = auth.register(req);
        return "user " + user.getEmail() + " created with id " + user.getId();
    }

    @PostMapping("/login")
    public String login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }
}
