package br.com.matheusyure.bikefit.auth;

import br.com.matheusyure.bikefit.auth.AuthDtos.ChangePasswordRequest;
import br.com.matheusyure.bikefit.auth.AuthDtos.LoginRequest;
import br.com.matheusyure.bikefit.auth.AuthDtos.RegisterRequest;
import br.com.matheusyure.bikefit.common.ApiException;
import br.com.matheusyure.bikefit.user.Role;
import br.com.matheusyure.bikefit.user.User;
import br.com.matheusyure.bikefit.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final LoginAttemptLimiter limiter;

    public AuthService(UserRepository users, PasswordEncoder encoder, LoginAttemptLimiter limiter) {
        this.users = users;
        this.encoder = encoder;
        this.limiter = limiter;
    }

    /** Cadastro publico: sempre cria CLIENT, qualquer "role" enviada pelo formulario e ignorada. */
    @Transactional
    public User register(RegisterRequest req) {
        String email = normalizeEmail(req.email());
        if (users.findByEmail(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", "Este e-mail ja esta cadastrado.");
        }
        return users.save(new User(req.name().trim(), email, normalizePhone(req.phone()),
                Role.CLIENT, encoder.encode(req.password())));
    }

    @Transactional(readOnly = true)
    public User login(LoginRequest req) {
        String email = normalizeEmail(req.email());
        if (limiter.isBlocked(email)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS",
                    "Muitas tentativas. Tente novamente em alguns minutos.");
        }
        User user = users.findByEmail(email)
                .filter(u -> u.isActive() && encoder.matches(req.password(), u.getPasswordHash()))
                .orElse(null);
        if (user == null) {
            limiter.recordFailure(email);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "E-mail ou senha incorretos.");
        }
        limiter.reset(email);
        return user;
    }

    @Transactional(readOnly = true)
    public User me(UUID userId) {
        return users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Sessao invalida."));
    }

    /** Troca a senha e incrementa a versao do token; o chamador deve emitir um novo token. */
    @Transactional
    public User changePassword(UUID userId, ChangePasswordRequest req) {
        User user = me(userId);
        if (!encoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "WRONG_CURRENT_PASSWORD", "A senha atual esta incorreta.");
        }
        if (encoder.matches(req.newPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "SAME_PASSWORD", "A nova senha deve ser diferente da atual.");
        }
        user.changePassword(encoder.encode(req.newPassword()));
        return users.save(user);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    /** Guarda em formato internacional: "+5511999998888". Sem "+", assume Brasil (10 ou 11 digitos). */
    private static String normalizePhone(String raw) {
        String trimmed = raw.trim();
        String digits = trimmed.replaceAll("\\D", "");
        if (!trimmed.startsWith("+")) {
            if (digits.length() == 10 || digits.length() == 11) {
                digits = "55" + digits;
            }
        }
        if (digits.length() < 11 || digits.length() > 15) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PHONE", "Telefone invalido.");
        }
        return "+" + digits;
    }
}
