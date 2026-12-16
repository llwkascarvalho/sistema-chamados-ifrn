package br.edu.ifrn.chamados.controller;

import java.net.URI;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import br.edu.ifrn.chamados.dto.auth.*;
import br.edu.ifrn.chamados.dto.usuario.UsuarioResponse;
import br.edu.ifrn.chamados.service.AuthService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;

    @PostMapping("/registrar")
    public ResponseEntity<UsuarioResponse> registrar(@Valid @RequestBody RegistrarRequest request) {
        var response = auth.registrar(request);
        return ResponseEntity.created(URI.create("/usuarios/" + response.id())).body(response);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) { return auth.login(request); }
}
