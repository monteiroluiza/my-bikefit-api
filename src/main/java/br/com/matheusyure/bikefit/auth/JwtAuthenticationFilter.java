package br.com.matheusyure.bikefit.auth;

import br.com.matheusyure.bikefit.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Le o JWT (cookie ou cabecalho Authorization) e confere no banco se o usuario esta ativo
 * e se a versao do token ainda vale (trocar a senha invalida tokens antigos).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository users;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository users) {
        this.jwtService = jwtService;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String token = extractToken(request);
        if (token != null) {
            try {
                Jwt jwt = jwtService.decode(token);
                Number tokenVersion = jwt.getClaim("tv");
                if (tokenVersion != null) {
                    users.findById(UUID.fromString(jwt.getSubject()))
                            .filter(u -> u.isActive() && u.getTokenVersion() == tokenVersion.intValue())
                            .ifPresent(u -> {
                                var principal = new AuthenticatedUser(u.getId(), u.getEmail(), u.getRole());
                                var auth = UsernamePasswordAuthenticationToken.authenticated(principal, null,
                                        List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().name())));
                                SecurityContextHolder.getContext().setAuthentication(auth);
                            });
                }
            } catch (RuntimeException ignored) {
                // token invalido, expirado ou adulterado: segue como anonimo (resulta em 401 se a rota exigir login)
            }
        }
        chain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (AuthCookies.NAME.equals(c.getName())) {
                    return c.getValue();
                }
            }
        }
        return null;
    }
}
