package br.edu.ifrn.chamados.dto.usuario;

import jakarta.validation.constraints.*;

public record UsuarioAtualizacaoRequest(
        @Size(min = 1, max = 100) @Pattern(regexp = ".*\\S.*") String nome,
        @Email @Size(min = 1, max = 255) String email,
        @Size(min = 1, max = 30) @Pattern(regexp = ".*\\S.*") String matricula,
        @Positive Long setorId,
        @Size(min = 8, max = 72) String senha) {
}
