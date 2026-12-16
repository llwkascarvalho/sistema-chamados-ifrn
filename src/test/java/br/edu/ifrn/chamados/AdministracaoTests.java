package br.edu.ifrn.chamados;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import com.jayway.jsonpath.JsonPath;
import br.edu.ifrn.chamados.service.UsuarioService;
import br.edu.ifrn.chamados.repository.UsuarioRepository;

@SpringBootTest
@Transactional
class AdministracaoTests {
    @Autowired WebApplicationContext context;
    @Autowired UsuarioService usuarios;
    @Autowired UsuarioRepository repository;
    MockMvc mvc;

    @BeforeEach
    void configurar() { mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build(); }

    String login(String email, String senha) throws Exception {
        var result = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    @Test
    void devePermitirManutencaoDeSetorSomenteAoAdmin() throws Exception {
        String body = "{\"nome\":\"Biblioteca\",\"sigla\":\"BIB-TESTE\"}";
        for (String email : new String[]{"ana.silva@example.com", "carla.lima@example.com"}) {
            var token = login(email, "Chamados@123");
            mvc.perform(post("/setores").header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        }
        var admin = login("admin@ifrn.local", "Admin@123");
        mvc.perform(post("/setores").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
    }

    @Test
    void deveCadastrarEditarParcialmenteEDesativarTecnico() throws Exception {
        var admin = login("admin@ifrn.local", "Admin@123");
        String email = UUID.randomUUID() + "@example.com";
        var result = mvc.perform(post("/usuarios").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("""
                {"nome":"Tecnico novo","email":"%s","matricula":"123","tipo":"TECNICO",
                 "setorId":1,"senha":"Chamados@123"}
                """.formatted(email)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.senha").doesNotExist()).andReturn();
        Number id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        mvc.perform(patch("/usuarios/" + id).header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Nome atualizado\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Nome atualizado"))
                .andExpect(jsonPath("$.email").value(email)).andExpect(jsonPath("$.setorId").value(1));
        var tecnico = login(email, "Chamados@123");
        mvc.perform(patch("/usuarios/" + id + "/desativar").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(false));
        mvc.perform(get("/setores").header("Authorization", "Bearer " + tecnico))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "SOLICITANTE")
    void deveProtegerDesativacaoTambemNoMetodoDoService() {
        assertThrows(AccessDeniedException.class, () -> usuarios.desativar(3L));
        assertTrue(repository.findById(3L).orElseThrow().isAtivo());
    }

    @Test
    void naoDevePermitirQueSolicitanteCadastreTecnicos() throws Exception {
        var token = login("ana.silva@example.com", "Chamados@123");
        mvc.perform(post("/usuarios").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }
}
