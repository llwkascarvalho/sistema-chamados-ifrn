package br.edu.ifrn.chamados.dto.chamado;

import jakarta.validation.constraints.NotBlank;

public record InteracaoRequest(@NotBlank(message = "Texto e obrigatorio") String texto) {
}
