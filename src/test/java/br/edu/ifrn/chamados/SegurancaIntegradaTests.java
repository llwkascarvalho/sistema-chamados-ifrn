package br.edu.ifrn.chamados;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.stream.Stream;
import javax.crypto.spec.SecretKeySpec;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import br.edu.ifrn.chamados.model.TipoUsuario;
import br.edu.ifrn.chamados.repository.UsuarioRepository;

@SpringBootTest
@Transactional
class SegurancaIntegradaTests {
    @Autowired WebApplicationContext context;
    @Autowired JwtEncoder encoder;
    @Autowired UsuarioRepository usuarios;
    MockMvc mvc;

    @BeforeEach
    void configurar() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    static Stream<Arguments> rotasProtegidas() {
        return Stream.of(
                Arguments.of("GET", "/setores"),
                Arguments.of("GET", "/setores/1"),
                Arguments.of("POST", "/setores"),
                Arguments.of("PUT", "/setores/1"),
                Arguments.of("DELETE", "/setores/1"),
                Arguments.of("GET", "/setores/1/categorias"),
                Arguments.of("GET", "/categorias"),
                Arguments.of("GET", "/categorias/1"),
                Arguments.of("POST", "/categorias"),
                Arguments.of("PUT", "/categorias/1"),
                Arguments.of("DELETE", "/categorias/1"),
                Arguments.of("GET", "/usuarios"),
                Arguments.of("GET", "/usuarios/1"),
                Arguments.of("POST", "/usuarios"),
                Arguments.of("PUT", "/usuarios/1"),
                Arguments.of("PATCH", "/usuarios/1"),
                Arguments.of("PATCH", "/usuarios/3/desativar"),
                Arguments.of("GET", "/usuarios/1/chamados"),
                Arguments.of("GET", "/chamados"),
                Arguments.of("GET", "/chamados/1"),
                Arguments.of("POST", "/chamados"),
                Arguments.of("PATCH", "/chamados/1/assumir"),
                Arguments.of("PATCH", "/chamados/1/resolver"),
                Arguments.of("PATCH", "/chamados/1/cancelar"),
                Arguments.of("POST", "/chamados/1/interacoes"));
    }

    @ParameterizedTest(name = "Sem token: {0} {1} retorna 401")
    @MethodSource("rotasProtegidas")
    void deveProtegerTodasAsRotasAntesDeValidarOCorpo(String metodo, String caminho) throws Exception {
        conferirErro(mvc.perform(request(HttpMethod.valueOf(metodo), caminho)
                .contentType(MediaType.APPLICATION_JSON).content("{}")), 401, caminho);
    }

    static Stream<Arguments> acessosSemPermissao() {
        var administracao = new String[][]{
                {"POST", "/setores"}, {"PUT", "/setores/1"}, {"DELETE", "/setores/1"},
                {"POST", "/categorias"}, {"PUT", "/categorias/1"}, {"DELETE", "/categorias/1"},
                {"GET", "/usuarios"}, {"GET", "/usuarios/1"}, {"POST", "/usuarios"},
                {"PUT", "/usuarios/3"}, {"PATCH", "/usuarios/3"}, {"PATCH", "/usuarios/3/desativar"}};
        Stream<Arguments> cadastros = Stream.of("ana.silva@example.com", "carla.lima@example.com")
                .flatMap(email -> Stream.of(administracao)
                        .map(rota -> Arguments.of(email, rota[0], rota[1])));
        Stream<Arguments> chamados = Stream.of(
                Arguments.of("ana.silva@example.com", "PATCH", "/chamados/1/assumir"),
                Arguments.of("ana.silva@example.com", "PATCH", "/chamados/1/resolver"),
                Arguments.of("carla.lima@example.com", "POST", "/chamados"),
                Arguments.of("carla.lima@example.com", "PATCH", "/chamados/1/cancelar"),
                Arguments.of("admin@ifrn.local", "POST", "/chamados"),
                Arguments.of("admin@ifrn.local", "PATCH", "/chamados/1/assumir"),
                Arguments.of("admin@ifrn.local", "PATCH", "/chamados/1/resolver"),
                Arguments.of("admin@ifrn.local", "PATCH", "/chamados/1/cancelar"),
                Arguments.of("admin@ifrn.local", "POST", "/chamados/1/interacoes"));
        return Stream.concat(cadastros, chamados);
    }

    @ParameterizedTest(name = "Perfil de {0}: {1} {2} retorna 403")
    @MethodSource("acessosSemPermissao")
    void deveNegarAcoesDeOutrosPerfis(String email, String metodo, String caminho) throws Exception {
        String token = login(email);
        conferirErro(mvc.perform(request(HttpMethod.valueOf(metodo), caminho)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{}")), 403, caminho);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bearer", "Bearer ", "Basic YW5hOnNlbmhh", "Bearer token-inexistente"})
    void deveRejeitarCabecalhosQueNaoAutenticam(String authorization) throws Exception {
        conferirErro(mvc.perform(get("/setores").header("Authorization", authorization)), 401, "/setores");
    }

    @Test
    void deveRejeitarTokenDeOutroEmissor() throws Exception {
        var claims = claims("ana.silva@example.com", "SOLICITANTE").issuer("outra-api").build();
        conferirTokenInvalido(assinar(encoder, claims));
    }

    @Test
    void deveRejeitarTokenAssinadoComOutraChave() throws Exception {
        var chave = new SecretKeySpec("chave-de-teste-diferente-da-chave-da-api".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var outroEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(chave));
        conferirTokenInvalido(assinar(outroEncoder, claims("ana.silva@example.com", "SOLICITANTE").build()));
    }

    @Test
    void deveRejeitarTokenAntesDoInicioDeValidade() throws Exception {
        var claims = claims("ana.silva@example.com", "SOLICITANTE")
                .notBefore(Instant.now().plusSeconds(600)).build();
        conferirTokenInvalido(assinar(encoder, claims));
    }

    @Test
    void deveRejeitarTokenDeUsuarioQueNaoExiste() throws Exception {
        conferirTokenInvalido(assinar(encoder, claims("inexistente@example.com", "SOLICITANTE").build()));
    }

    @Test
    void naoDeveReutilizarAutenticacaoNaRequisicaoSeguinteSemToken() throws Exception {
        String token = login("ana.silva@example.com");
        mvc.perform(get("/setores").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"));
        conferirErro(mvc.perform(get("/setores")), 401, "/setores");
    }

    @Test
    void deveUsarPerfilAtualDoBancoEmVezDeConfiarEmPrivilegiosDoToken() throws Exception {
        String token = assinar(encoder, claims("ana.silva@example.com", "ADMIN").build());
        conferirErro(mvc.perform(get("/usuarios").header("Authorization", "Bearer " + token)), 403, "/usuarios");
    }

    @Test
    void deveAplicarMudancaDePerfilMesmoComTokenAnterior() throws Exception {
        String token = login("carla.lima@example.com");
        var usuario = usuarios.findByEmailIgnoreCase("carla.lima@example.com").orElseThrow();
        usuario.setTipo(TipoUsuario.SOLICITANTE);
        usuario.setSetor(null);
        usuarios.flush();
        conferirErro(mvc.perform(request(HttpMethod.PATCH, "/chamados/1/assumir")
                .header("Authorization", "Bearer " + token)), 403, "/chamados/1/assumir");
    }

    @Test
    void loginDeveAceitarEmailSemDiferenciarMaiusculas() throws Exception {
        String token = login("ANA.SILVA@EXAMPLE.COM");
        mvc.perform(get("/setores").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
    }

    @Test
    void consultasAdministrativasNaoDevemExporSenhaNemDetalhesDoUserDetails() throws Exception {
        String token = login("admin@ifrn.local");
        mvc.perform(get("/usuarios/3").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tipo").value("TECNICO"))
                .andExpect(jsonPath("$.senha").doesNotExist()).andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.authorities").doesNotExist());
        mvc.perform(get("/usuarios").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[*].senha").isEmpty())
                .andExpect(jsonPath("$.content[*].password").isEmpty())
                .andExpect(jsonPath("$.content[*].authorities").isEmpty());
    }

    private JwtClaimsSet.Builder claims(String email, String perfil) {
        Instant agora = Instant.now();
        return JwtClaimsSet.builder().issuer("chamados-ifrn").subject(email).claim("perfil", perfil)
                .issuedAt(agora).expiresAt(agora.plusSeconds(3600));
    }

    private String assinar(JwtEncoder encoderDoToken, JwtClaimsSet claims) {
        return encoderDoToken.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private void conferirTokenInvalido(String token) throws Exception {
        conferirErro(mvc.perform(get("/setores").header("Authorization", "Bearer " + token)), 401, "/setores");
    }

    private void conferirErro(ResultActions result, int codigo, String caminho) throws Exception {
        result.andExpect(status().is(codigo)).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(codigo)).andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.mensagem").isNotEmpty()).andExpect(jsonPath("$.caminho").value(caminho))
                .andExpect(jsonPath("$.trace").doesNotExist()).andExpect(jsonPath("$.senha").doesNotExist());
    }

    private String login(String email) throws Exception {
        String senha = email.equals("admin@ifrn.local") ? "Admin@123" : "Chamados@123";
        var result = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }
}
