package br.edu.ifrn.chamados;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import br.edu.ifrn.chamados.mapper.UsuarioMapperImpl;
import br.edu.ifrn.chamados.dto.usuario.UsuarioRequest;
import br.edu.ifrn.chamados.model.*;

class UsuarioSegurancaTests {
    @Test
    void deveExporPerfilEEstadoParaOSpringSecurity() {
        var usuario = new Usuario(); usuario.setEmail("admin@example.com"); usuario.setTipo(TipoUsuario.ADMIN);
        assertEquals("admin@example.com", usuario.getUsername());
        assertEquals("ROLE_ADMIN", usuario.getAuthorities().iterator().next().getAuthority());
        assertTrue(usuario.isEnabled()); usuario.setAtivo(false); assertFalse(usuario.isEnabled());
    }

    @Test
    void deveIgnorarSenhaNoMapperEPermitirBCrypt() {
        var usuario = new UsuarioMapperImpl().toEntity(new UsuarioRequest("Ana", "ana@example.com", "1", TipoUsuario.SOLICITANTE, null, "Chamados@123"));
        assertNull(usuario.getSenha());
        var encoder = new BCryptPasswordEncoder(); usuario.setSenha(encoder.encode("Chamados@123"));
        assertNotEquals("Chamados@123", usuario.getSenha());
        assertTrue(encoder.matches("Chamados@123", usuario.getPassword()));
        assertFalse(encoder.matches("incorreta", usuario.getPassword()));
    }
}
