package br.com.matheusyure.bikefit.auth;

import br.com.matheusyure.bikefit.auth.AuthDtos.ChangePasswordRequest;
import br.com.matheusyure.bikefit.auth.AuthDtos.LoginRequest;
import br.com.matheusyure.bikefit.auth.AuthDtos.RegisterRequest;
import br.com.matheusyure.bikefit.auth.AuthDtos.UserResponse;
import br.com.matheusyure.bikefit.user.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final JwtService jwt;
    private final AuthCookies cookies;

    public AuthController(AuthService auth, JwtService jwt, AuthCookies cookies) {
        this.auth = auth;
        this.jwt = jwt;
        this.cookies = cookies;
    }

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest req) {
        return withSession(HttpStatus.CREATED, auth.register(req));
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest req) {
        return withSession(HttpStatus.OK, auth.login(req));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookies.clear()).build();
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return UserResponse.from(auth.me(principal.id()));
    }

    @PostMapping("/change-password")
    public ResponseEntity<UserResponse> changePassword(@AuthenticationPrincipal AuthenticatedUser principal,
                                                       @Valid @RequestBody ChangePasswordRequest req) {
        return withSession(HttpStatus.OK, auth.changePassword(principal.id(), req));
    }

    private ResponseEntity<UserResponse> withSession(HttpStatus status, User user) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookies.issue(jwt.issue(user)))
                .body(UserResponse.from(user));
    }
}
