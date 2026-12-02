package br.com.matheusyure.bikefit.seed;

import br.com.matheusyure.bikefit.user.Role;
import br.com.matheusyure.bikefit.user.User;
import br.com.matheusyure.bikefit.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Cria a conta do prestador na primeira execucao. O cadastro publico nunca cria prestadores.
 */
@Component
public class ProviderSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProviderSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String name;
    private final String email;
    private final String phone;
    private final String password;

    public ProviderSeeder(UserRepository users,
                          PasswordEncoder encoder,
                          @Value("${app.seed.provider.name}") String name,
                          @Value("${app.seed.provider.email}") String email,
                          @Value("${app.seed.provider.phone}") String phone,
                          @Value("${app.seed.provider.password}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.PROVIDER)) {
            return;
        }
        if (email.isBlank() || password.isBlank()) {
            log.warn("Nenhum prestador cadastrado e app.seed.provider.email/password nao configurados.");
            return;
        }
        users.save(new User(name, email.trim().toLowerCase(), phone, Role.PROVIDER, encoder.encode(password)));
        log.info("Conta do prestador criada: {}", email);
    }
}
