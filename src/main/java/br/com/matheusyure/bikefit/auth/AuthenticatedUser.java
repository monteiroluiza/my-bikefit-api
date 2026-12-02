package br.com.matheusyure.bikefit.auth;

import br.com.matheusyure.bikefit.user.Role;

import java.util.UUID;

/** Principal colocado no contexto de seguranca apos validar o JWT. */
public record AuthenticatedUser(UUID id, String email, Role role) {
}
