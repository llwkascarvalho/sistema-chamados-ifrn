package br.edu.ifrn.chamados.dto.auth;

import java.time.Instant;

public record LoginResponse(String token, String tipo, Instant expiraEm) {
}
