package br.edu.ifrn.chamados.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import br.edu.ifrn.chamados.dto.usuario.UsuarioRequest;
import br.edu.ifrn.chamados.model.TipoUsuario;
import br.edu.ifrn.chamados.mapper.UsuarioMapper;
import br.edu.ifrn.chamados.repository.UsuarioRepository;

@Component
public class AdminSeed implements CommandLineRunner {
    private final UsuarioRepository usuarios;
    private final UsuarioMapper mapper;
    private final PasswordEncoder encoder;
    private final String email;
    private final String senha;

    public AdminSeed(UsuarioRepository usuarios, UsuarioMapper mapper, PasswordEncoder encoder,
            @Value("${app.admin.email}") String email, @Value("${app.admin.password}") String senha) {
        this.usuarios = usuarios; this.mapper = mapper; this.encoder = encoder;
        this.email = email; this.senha = senha;
    }

    @Override
    @Transactional
    public void run(String... args) {
        var existente = usuarios.findByEmailIgnoreCase(email);
        if (existente.isPresent()) {
            if (existente.get().getTipo() != TipoUsuario.ADMIN)
                throw new IllegalStateException("Email do seed ADMIN ja pertence a outro perfil");
            return;
        }
        if (senha.length() < 8 || senha.length() > 72) throw new IllegalStateException("Senha do ADMIN deve ter entre 8 e 72 caracteres");
        var admin = mapper.toEntity(new UsuarioRequest("Administrador", email, "ADMIN", TipoUsuario.ADMIN, null, senha));
        admin.setSenha(encoder.encode(senha));
        usuarios.save(admin);
    }
}
