package br.edu.ifrn.chamados;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@Transactional
class AcessoChamadosTests {
    @Autowired WebApplicationContext context;
    MockMvc mvc;
    String ana, bruno, carla, diego, admin;

    @BeforeEach
    void configurar() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        ana = login("ana.silva@example.com", "Chamados@123");
        bruno = login("bruno.souza@example.com", "Chamados@123");
        carla = login("carla.lima@example.com", "Chamados@123");
        diego = login("diego.santos@example.com", "Chamados@123");
        admin = login("admin@ifrn.local", "Admin@123");
    }

    String login(String email, String senha) throws Exception {
        var result = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    long abrir(String token, int categoria) throws Exception {
        var result = mvc.perform(post("/chamados").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("""
                {"titulo":"Sem rede","descricao":"Falha de conexao","local":"Lab 1",
                 "categoriaId":%d,"solicitanteId":99999}
                """.formatted(categoria)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("ABERTO"))
                .andExpect(jsonPath("$.prioridade").value("MEDIA")).andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    @Test
    void deveUsarDonoAutenticadoEImpedirConsultaDeOutroSolicitante() throws Exception {
        long id = abrir(ana, 1);
        mvc.perform(get("/chamados/" + id).header("Authorization", "Bearer " + ana))
                .andExpect(status().isOk()).andExpect(jsonPath("$.solicitanteId").value(1));
        mvc.perform(get("/chamados/" + id).header("Authorization", "Bearer " + bruno))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(get("/usuarios/1/chamados").header("Authorization", "Bearer " + bruno))
                .andExpect(status().isForbidden());
        mvc.perform(get("/chamados?solicitanteId=1").header("Authorization", "Bearer " + bruno))
                .andExpect(status().isForbidden());
    }

    @Test
    void deveRestringirListagemPorDonoESetorAntesDaPaginacao() throws Exception {
        long cotic = abrir(ana, 1);
        long manutencao = abrir(bruno, 3);
        mvc.perform(get("/chamados?size=50").header("Authorization", "Bearer " + ana))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(cotic));
        mvc.perform(get("/chamados?size=50").header("Authorization", "Bearer " + carla))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(cotic));
        mvc.perform(get("/chamados?size=50").header("Authorization", "Bearer " + diego))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(manutencao));
        mvc.perform(get("/chamados?size=50").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/chamados?setorId=2").header("Authorization", "Bearer " + carla))
                .andExpect(status().isForbidden());
    }

    @Test
    void tecnicoNaoPodeConsultarAssumirOuResolverDeOutroSetor() throws Exception {
        long id = abrir(ana, 1);
        mvc.perform(get("/chamados/" + id).header("Authorization", "Bearer " + diego))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/chamados/" + id + "/assumir").header("Authorization", "Bearer " + diego))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/chamados/" + id + "/resolver").header("Authorization", "Bearer " + diego)
                .contentType(MediaType.APPLICATION_JSON).content("{\"solucao\":\"Corrigido\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void devePersistirFluxoAutenticadoComHistoricoERejeitarInteracaoAposEncerrar() throws Exception {
        long id = abrir(ana, 1);
        mvc.perform(patch("/chamados/" + id + "/assumir").header("Authorization", "Bearer " + carla)
                .contentType(MediaType.APPLICATION_JSON).content("{\"tecnicoId\":4}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tecnicoId").value(3));
        mvc.perform(patch("/chamados/" + id + "/assumir").header("Authorization", "Bearer " + carla))
                .andExpect(status().isConflict());
        mvc.perform(post("/chamados/" + id + "/interacoes").header("Authorization", "Bearer " + carla)
                .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"Verificando\",\"autorId\":1}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.autorId").value(3));
        mvc.perform(post("/chamados/" + id + "/interacoes").header("Authorization", "Bearer " + bruno)
                .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"Teste\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/chamados/" + id + "/resolver").header("Authorization", "Bearer " + carla)
                .contentType(MediaType.APPLICATION_JSON).content("{\"solucao\":\"Rede restabelecida\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESOLVIDO"))
                .andExpect(jsonPath("$.dataFechamento").exists());
        mvc.perform(get("/chamados/" + id).header("Authorization", "Bearer " + ana))
                .andExpect(status().isOk()).andExpect(jsonPath("$.interacoes[0].autorId").value(3));
        mvc.perform(post("/chamados/" + id + "/interacoes").header("Authorization", "Bearer " + ana)
                .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"Novo texto\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void apenasOTecnicoAtribuidoPodeInteragirEResolverMesmoDentroDoSetor() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        mvc.perform(post("/usuarios").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("""
                {"nome":"Outro tecnico","email":"%s","matricula":"321","tipo":"TECNICO",
                 "setorId":1,"senha":"Chamados@123"}
                """.formatted(email))).andExpect(status().isCreated());
        String outro = login(email, "Chamados@123");
        long id = abrir(ana, 1);
        mvc.perform(patch("/chamados/" + id + "/assumir").header("Authorization", "Bearer " + carla))
                .andExpect(status().isOk());
        mvc.perform(get("/chamados/" + id).header("Authorization", "Bearer " + outro)).andExpect(status().isOk());
        mvc.perform(patch("/chamados/" + id + "/resolver").header("Authorization", "Bearer " + outro)
                .contentType(MediaType.APPLICATION_JSON).content("{\"solucao\":\"Corrigido\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/chamados/" + id + "/interacoes").header("Authorization", "Bearer " + outro)
                .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"Teste\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void somenteODonoPodeCancelarEPerfisNaoPodemExecutarAcoesAlheias() throws Exception {
        long id = abrir(ana, 1);
        mvc.perform(patch("/chamados/" + id + "/cancelar").header("Authorization", "Bearer " + bruno))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/chamados/" + id + "/cancelar").header("Authorization", "Bearer " + ana))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELADO"));
        mvc.perform(post("/chamados").header("Authorization", "Bearer " + carla)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/chamados/" + id + "/assumir").header("Authorization", "Bearer " + admin))
                .andExpect(status().isForbidden());
    }
}
