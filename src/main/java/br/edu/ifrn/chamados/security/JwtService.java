package br.edu.ifrn.chamados.security;

import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import br.edu.ifrn.chamados.model.Usuario;

@Service
public class JwtService {
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final long expiracao;

    public JwtService(JwtEncoder encoder, JwtDecoder decoder,
            @Value("${security.jwt.expiration}") long expiracao) {
        if (expiracao <= 0) throw new IllegalArgumentException("Expiracao JWT deve ser positiva");
        this.encoder = encoder; this.decoder = decoder; this.expiracao = expiracao;
    }

    public Jwt gerar(Usuario usuario) {
        Instant agora = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("chamados-ifrn")
                .subject(usuario.getEmail()).claim("perfil", usuario.getTipo().name())
                .issuedAt(agora).expiresAt(agora.plusSeconds(expiracao)).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims));
    }

    public Jwt validar(String token) { return decoder.decode(token); }
}
