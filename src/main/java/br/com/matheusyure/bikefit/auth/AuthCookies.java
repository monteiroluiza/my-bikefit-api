package br.com.matheusyure.bikefit.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class AuthCookies {

    public static final String NAME = "access_token";

    private final JwtService jwt;
    private final boolean secure;

    public AuthCookies(JwtService jwt, @Value("${app.auth.cookie-secure}") boolean secure) {
        this.jwt = jwt;
        this.secure = secure;
    }

    public String issue(String token) {
        return ResponseCookie.from(NAME, token)
                .httpOnly(true).secure(secure).sameSite("Lax").path("/")
                .maxAge(jwt.lifetime()).build().toString();
    }

    public String clear() {
        return ResponseCookie.from(NAME, "")
                .httpOnly(true).secure(secure).sameSite("Lax").path("/")
                .maxAge(0).build().toString();
    }
}
