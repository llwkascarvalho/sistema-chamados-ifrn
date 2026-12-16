package br.edu.ifrn.chamados.dto.chamado;

import jakarta.validation.constraints.NotBlank;

public record ResolverChamadoRequest(@NotBlank(message = "Solucao e obrigatoria") String solucao) {
}
