package br.edu.ifrn.chamados;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import com.jayway.jsonpath.JsonPath;
import br.edu.ifrn.chamados.security.JwtService;
import br.edu.ifrn.chamados.repository.UsuarioRepository;

@SpringBootTest
@Transactional
class AutenticacaoTests {
    @Autowired WebApplicationContext context;
    @Autowired UsuarioRepository usuarios;
    @Autowired JwtService jwt;
    @Autowired JwtEncoder encoder;
    MockMvc mvc;

    @BeforeEach
    void configurar() { mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build(); }

    String login(String email, String senha) throws Exception {
        var result = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.expiraEm").exists())
                .andExpect(jsonPath("$.senha").doesNotExist()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    @Test
    void deveExigirTokenERetornarJsonPadronizado() throws Exception {
        mvc.perform(get("/setores")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401)).andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.mensagem").exists()).andExpect(jsonPath("$.caminho").value("/setores"));
    }

    @Test
    void deveRejeitarTokenMalformadoEAssinaturaAdulterada() throws Exception {
        var token = login("admin@ifrn.local", "Admin@123");
        for (String invalido : new String[]{"invalido", token.substring(0, token.lastIndexOf('.') + 1) + "invalido"}) {
            mvc.perform(get("/setores").header("Authorization", "Bearer " + invalido))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        }
    }

    @Test
    void deveRegistrarSempreSolicitanteSemExporSenha() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        mvc.perform(post("/auth/registrar").contentType(MediaType.APPLICATION_JSON).content("""
                {"nome":"Nova pessoa","email":"%s","matricula":"123","senha":"Chamados@123",
                 "tipo":"ADMIN","setorId":1}
                """.formatted(email)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.tipo").value("SOLICITANTE"))
                .andExpect(jsonPath("$.senha").doesNotExist()).andExpect(jsonPath("$.password").doesNotExist());
        var usuario = usuarios.findByEmailIgnoreCase(email).orElseThrow();
        assertNotEquals("Chamados@123", usuario.getSenha());
        assertTrue(usuario.getSenha().startsWith("$2a$"));
        assertNotNull(login(email, "Chamados@123"));
    }

    @Test
    void deveEmitirTokenComSubjectPerfilEExpiracao() throws Exception {
        var token = login("admin@ifrn.local", "Admin@123");
        var decoded = jwt.validar(token);
        assertEquals("admin@ifrn.local", decoded.getSubject());
        assertEquals("ADMIN", decoded.getClaimAsString("perfil"));
        assertTrue(decoded.getExpiresAt().isAfter(Instant.now()));
        mvc.perform(get("/setores").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void deveRejeitarCredenciaisIncorretas() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@ifrn.local\",\"senha\":\"incorreta\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void deveRejeitarTokenExpirado() throws Exception {
        var claims = JwtClaimsSet.builder().issuer("chamados-ifrn").subject("admin@ifrn.local")
                .claim("perfil", "ADMIN").issuedAt(Instant.now().minusSeconds(3600))
                .expiresAt(Instant.now().minusSeconds(120)).build();
        var token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims));
        mvc.perform(get("/setores").header("Authorization", "Bearer " + token.getTokenValue()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveBloquearUsuarioDesativadoInclusiveComTokenAnterior() throws Exception {
        var token = login("carla.lima@example.com", "Chamados@123");
        var usuario = usuarios.findByEmailIgnoreCase("carla.lima@example.com").orElseThrow();
        usuario.setAtivo(false); usuarios.flush();
        mvc.perform(get("/setores").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"carla.lima@example.com\",\"senha\":\"Chamados@123\"}"))
                .andExpect(status().isUnauthorized());
    }
}
