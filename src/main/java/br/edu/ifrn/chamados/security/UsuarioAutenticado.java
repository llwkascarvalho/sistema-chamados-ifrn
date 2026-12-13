package br.edu.ifrn.chamados.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import br.edu.ifrn.chamados.model.Usuario;

@Component
public class UsuarioAutenticado {
    public Usuario atual() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Usuario usuario) || !usuario.isAtivo()) {
            throw new AuthenticationCredentialsNotFoundException("Autenticacao necessaria");
        }
        return usuario;
    }
}
