package br.edu.ifrn.chamados.service;

import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import br.edu.ifrn.chamados.dto.auth.*;
import br.edu.ifrn.chamados.dto.usuario.UsuarioResponse;
import br.edu.ifrn.chamados.model.*;
import br.edu.ifrn.chamados.mapper.UsuarioMapper;
import br.edu.ifrn.chamados.repository.UsuarioRepository;
import br.edu.ifrn.chamados.exception.RegraNegocioException;
import br.edu.ifrn.chamados.security.JwtService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UsuarioRepository usuarios;
    private final UsuarioMapper mapper;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwt;

    @Transactional
    public UsuarioResponse registrar(RegistrarRequest request) {
        if (usuarios.existsByEmailIgnoreCase(request.email())) throw new RegraNegocioException("Email ja cadastrado");
        var usuario = mapper.registrar(request);
        usuario.setTipo(TipoUsuario.SOLICITANTE);
        usuario.setSenha(encoder.encode(request.senha()));
        return mapper.toResponse(usuarios.save(usuario));
    }

    public LoginResponse login(LoginRequest request) {
        var authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.senha()));
        var usuario = (Usuario) authentication.getPrincipal();
        var token = jwt.gerar(usuario);
        return new LoginResponse(token.getTokenValue(), "Bearer", token.getExpiresAt());
    }
}
