package br.edu.ifrn.chamados;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import br.edu.ifrn.chamados.model.Usuario;

final class AutenticacaoTeste {
    private AutenticacaoTeste() { }
    static void como(Usuario usuario) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(usuario, null, usuario.getAuthorities()));
    }
    static void limpar() { SecurityContextHolder.clearContext(); }
}
