package br.edu.ifrn.chamados.dto.auth;

import jakarta.validation.constraints.*;

public record RegistrarRequest(
        @NotBlank @Size(max = 100) String nome,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 30) String matricula,
        @NotBlank @Size(min = 8, max = 72) String senha) {
}
