package br.edu.ifrn.chamados;

import br.edu.ifrn.chamados.mapper.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.edu.ifrn.chamados.dto.chamado.ChamadoRequest;
import br.edu.ifrn.chamados.dto.chamado.InteracaoRequest;
import br.edu.ifrn.chamados.dto.chamado.ResolverChamadoRequest;
import br.edu.ifrn.chamados.exception.RecursoNaoEncontradoException;
import br.edu.ifrn.chamados.exception.RegraNegocioException;
import br.edu.ifrn.chamados.model.Categoria;
import br.edu.ifrn.chamados.model.Chamado;
import br.edu.ifrn.chamados.model.Interacao;
import br.edu.ifrn.chamados.model.Prioridade;
import br.edu.ifrn.chamados.model.Setor;
import br.edu.ifrn.chamados.model.StatusChamado;
import br.edu.ifrn.chamados.model.TipoUsuario;
import br.edu.ifrn.chamados.model.Usuario;
import br.edu.ifrn.chamados.repository.CategoriaRepository;
import br.edu.ifrn.chamados.repository.ChamadoRepository;
import br.edu.ifrn.chamados.repository.InteracaoRepository;
import br.edu.ifrn.chamados.repository.UsuarioRepository;
import br.edu.ifrn.chamados.service.ChamadoService;

@ExtendWith(MockitoExtension.class)
class ChamadoServiceTests {
    @AfterEach
    void limparAutenticacao() { AutenticacaoTeste.limpar(); }


    @Mock private ChamadoRepository chamados;
    @Mock private UsuarioRepository usuarios;
    @Mock private CategoriaRepository categorias;
    @Mock private InteracaoRepository interacoes;

    private ChamadoService service;
    private Usuario solicitante;
    private Usuario tecnico;
    private Categoria categoria;

    @BeforeEach
    void configurar() {
        service = new ChamadoService(new ChamadoMapperImpl(new InteracaoMapperImpl()), new InteracaoMapperImpl(), chamados, usuarios, categorias, interacoes, new br.edu.ifrn.chamados.security.UsuarioAutenticado());
        Setor setor = new Setor();
        setor.setId(1L);
        solicitante = usuario(1L, TipoUsuario.SOLICITANTE, null);
        tecnico = usuario(2L, TipoUsuario.TECNICO, setor);
        categoria = new Categoria();
        categoria.setId(1L);
        categoria.setSetor(setor);

        AutenticacaoTeste.como(solicitante);
    }

    @Test
    void deveAbrirComStatusDataEPrioridadePadrao() {
        prepararAbertura();
        var response = service.abrir(abertura(null));
        assertEquals(StatusChamado.ABERTO, response.status());
        assertEquals(Prioridade.MEDIA, response.prioridade());
        assertNotNull(response.dataAbertura());
        assertNull(response.dataFechamento());
        assertNull(response.tecnicoId());
        assertEquals(0, response.interacoes().size());
    }

    @ParameterizedTest
    @EnumSource(Prioridade.class)
    void devePreservarPrioridadeInformada(Prioridade prioridade) {
        prepararAbertura();
        assertEquals(prioridade, service.abrir(abertura(prioridade)).prioridade());
    }

    @Test
    void deveRejeitarAberturaPorTecnico() {
        AutenticacaoTeste.como(tecnico);
        assertThrows(AccessDeniedException.class, () -> service.abrir(abertura(null)));
        verify(chamados, never()).save(any());
    }

    @Test
    void deveExigirAutenticacaoParaAbrir() {
        AutenticacaoTeste.limpar();
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> service.abrir(abertura(null)));
    }

    @Test
    void deveRejeitarCategoriaInexistente() {
        AutenticacaoTeste.como(solicitante);
        assertThrows(RecursoNaoEncontradoException.class, () -> service.abrir(abertura(null)));
        verify(chamados, never()).save(any());
    }

    @Test
    void deveDetalharComInteracoes() {
        Chamado chamado = prepararChamado(StatusChamado.EM_ATENDIMENTO);
        Interacao interacao = new Interacao();
        interacao.setId(5L);
        interacao.setTexto("Verificando a rede");
        interacao.setAutor(tecnico);
        interacao.setDataHora(LocalDateTime.now());
        chamado.getInteracoes().add(interacao);
        var response = service.buscar(10L);
        assertEquals(2L, response.tecnicoId());
        assertEquals("Verificando a rede", response.interacoes().getFirst().texto());
        assertEquals(2L, response.interacoes().getFirst().autorId());
    }

    @Test
    void deveRetornarErroParaChamadoInexistenteEmTodasAsAcoes() {
        assertThrows(RecursoNaoEncontradoException.class, () -> service.buscar(99L));
        AutenticacaoTeste.como(tecnico);
        assertThrows(RecursoNaoEncontradoException.class, () -> service.assumir(99L));
        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.resolver(99L, new ResolverChamadoRequest("Resolvido")));
        AutenticacaoTeste.como(solicitante);
        assertThrows(RecursoNaoEncontradoException.class, () -> service.cancelar(99L));
        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.registrarInteracao(99L, new InteracaoRequest("Teste")));
    }

    @Test
    void deveAssumirComTecnicoDoSetor() {
        prepararChamado(StatusChamado.ABERTO);
        AutenticacaoTeste.como(tecnico);
        permitirSalvar();
        var response = service.assumir(10L);
        assertEquals(StatusChamado.EM_ATENDIMENTO, response.status());
        assertEquals(2L, response.tecnicoId());
        assertNull(response.dataFechamento());
    }

    @ParameterizedTest
    @EnumSource(value = StatusChamado.class, names = "ABERTO", mode = EnumSource.Mode.EXCLUDE)
    void deveImpedirAssumirChamadoQueNaoEstaAberto(StatusChamado status) {
        prepararChamado(status);
        AutenticacaoTeste.como(tecnico);
        assertThrows(RegraNegocioException.class, () -> service.assumir(10L));
        verify(chamados, never()).save(any());
    }

    @Test
    void deveImpedirTecnicoDeOutroSetor() {
        prepararChamado(StatusChamado.ABERTO);
        Setor outroSetor = new Setor();
        outroSetor.setId(2L);
        tecnico.setSetor(outroSetor);
        AutenticacaoTeste.como(tecnico);
        assertThrows(AccessDeniedException.class, () -> service.assumir(10L));
        verify(chamados, never()).save(any());
    }

    @Test
    void deveImpedirSolicitanteDeAssumir() {
        prepararChamado(StatusChamado.ABERTO);
        AutenticacaoTeste.como(solicitante);
        assertThrows(AccessDeniedException.class, () -> service.assumir(10L));
    }

    @Test
    void deveImpedirTecnicoSemSetorDeAssumir() {
        prepararChamado(StatusChamado.ABERTO);
        tecnico.setSetor(null);
        AutenticacaoTeste.como(tecnico);
        assertThrows(AccessDeniedException.class, () -> service.assumir(10L));
    }

    @Test
    void deveResolverComTecnicoAtribuidoESolucao() {
        prepararChamado(StatusChamado.EM_ATENDIMENTO);
        AutenticacaoTeste.como(tecnico);
        permitirSalvar();
        var response = service.resolver(10L, new ResolverChamadoRequest("Cabo substituido"));
        assertEquals(StatusChamado.RESOLVIDO, response.status());
        assertEquals("Cabo substituido", response.solucao());
        assertNotNull(response.dataFechamento());
    }

    @ParameterizedTest
    @EnumSource(value = StatusChamado.class, names = "EM_ATENDIMENTO", mode = EnumSource.Mode.EXCLUDE)
    void deveImpedirResolverForaDeAtendimento(StatusChamado status) {
        prepararChamado(status);
        AutenticacaoTeste.como(tecnico);
        assertThrows(RegraNegocioException.class,
                () -> service.resolver(10L, new ResolverChamadoRequest("Cabo substituido")));
        verify(chamados, never()).save(any());
    }

    @Test
    void deveImpedirOutroTecnicoDeResolver() {
        prepararChamado(StatusChamado.EM_ATENDIMENTO);
        AutenticacaoTeste.como(usuario(3L, TipoUsuario.TECNICO, tecnico.getSetor()));
        assertThrows(AccessDeniedException.class,
                () -> service.resolver(10L, new ResolverChamadoRequest("Cabo substituido")));
        verify(chamados, never()).save(any());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\n\t"})
    void deveExigirSolucaoNoService(String solucao) {
        prepararChamado(StatusChamado.EM_ATENDIMENTO);
        AutenticacaoTeste.como(tecnico);
        assertThrows(RegraNegocioException.class,
                () -> service.resolver(10L, new ResolverChamadoRequest(solucao)));
        verify(chamados, never()).save(any());
    }

    @Test
    void deveCancelarPeloProprioSolicitante() {
        prepararChamado(StatusChamado.ABERTO);
        AutenticacaoTeste.como(solicitante);
        permitirSalvar();
        var response = service.cancelar(10L);
        assertEquals(StatusChamado.CANCELADO, response.status());
        assertNotNull(response.dataFechamento());
    }

    @ParameterizedTest
    @EnumSource(value = StatusChamado.class, names = "ABERTO", mode = EnumSource.Mode.EXCLUDE)
    void deveImpedirCancelarDepoisDaAbertura(StatusChamado status) {
        prepararChamado(status);
        assertThrows(RegraNegocioException.class, () -> service.cancelar(10L));
        verify(chamados, never()).save(any());
    }

    @Test
    void deveImpedirCancelamentoPorOutroSolicitante() {
        prepararChamado(StatusChamado.ABERTO);
        AutenticacaoTeste.como(usuario(3L, TipoUsuario.SOLICITANTE, null));
        assertThrows(AccessDeniedException.class, () -> service.cancelar(10L));
        verify(chamados, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2})
    void devePermitirInteracoesDosParticipantes(Long autorId) {
        prepararChamado(StatusChamado.EM_ATENDIMENTO);
        AutenticacaoTeste.como(autorId == 1 ? solicitante : tecnico);
        when(interacoes.save(any(Interacao.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        var response = service.registrarInteracao(10L, new InteracaoRequest("Verificando"));
        assertEquals(autorId, response.autorId());
        assertEquals("Verificando", response.texto());
        assertNotNull(response.dataHora());
        assertEquals(1, service.buscar(10L).interacoes().size());
    }

    @Test
    void devePermitirInteracaoDoSolicitanteAntesDeAtribuirTecnico() {
        prepararChamado(StatusChamado.ABERTO);
        AutenticacaoTeste.como(solicitante);
        when(interacoes.save(any(Interacao.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        assertEquals(1L, service.registrarInteracao(10L, new InteracaoRequest("Mais detalhes")).autorId());
    }

    @ParameterizedTest
    @EnumSource(value = TipoUsuario.class)
    void deveRejeitarInteracoesDeTerceiros(TipoUsuario tipo) {
        prepararChamado(StatusChamado.EM_ATENDIMENTO);
        AutenticacaoTeste.como(usuario(3L, tipo, tecnico.getSetor()));
        assertThrows(AccessDeniedException.class,
                () -> service.registrarInteracao(10L, new InteracaoRequest("Teste")));
        verify(interacoes, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = StatusChamado.class, names = {"RESOLVIDO", "CANCELADO"})
    void deveBloquearInteracoesDepoisDoEncerramento(StatusChamado status) {
        prepararChamado(status);
        assertThrows(RegraNegocioException.class,
                () -> service.registrarInteracao(10L, new InteracaoRequest("Teste")));
        verify(interacoes, never()).save(any());
    }

    @Test
    void deveExigirAutenticacaoNasAcoes() {
        AutenticacaoTeste.limpar();
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> service.assumir(10L));
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> service.cancelar(10L));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> service.registrarInteracao(10L, new InteracaoRequest("Teste")));
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> service.resolver(10L, new ResolverChamadoRequest("Resolvido")));
    }

    private void prepararAbertura() {
        AutenticacaoTeste.como(solicitante);
        when(categorias.findById(1L)).thenReturn(Optional.of(categoria));
        permitirSalvar();
    }

    private void permitirSalvar() {
        when(chamados.save(any(Chamado.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
    }

    private ChamadoRequest abertura(Prioridade prioridade) {
        return new ChamadoRequest("Sem rede", "Wi-Fi indisponivel", "Sala 1", prioridade, 1L);
    }

    private Chamado prepararChamado(StatusChamado status) {
        Chamado chamado = new Chamado();
        chamado.setId(10L);
        chamado.setSolicitante(solicitante);
        chamado.setCategoria(categoria);
        chamado.setStatus(status);
        if (status == StatusChamado.EM_ATENDIMENTO || status == StatusChamado.RESOLVIDO) {
            chamado.setTecnico(tecnico);
        }
        org.mockito.Mockito.lenient().when(chamados.findById(10L)).thenReturn(Optional.of(chamado));
        return chamado;
    }

    private Usuario usuario(Long id, TipoUsuario tipo, Setor setor) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setTipo(tipo);
        usuario.setSetor(setor);
        return usuario;
    }
}
