package br.edu.ifrn.chamados.service;

import java.time.LocalDateTime;
import java.util.Objects;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import br.edu.ifrn.chamados.dto.chamado.*;
import br.edu.ifrn.chamados.exception.*;
import br.edu.ifrn.chamados.mapper.ChamadoMapper;
import br.edu.ifrn.chamados.mapper.InteracaoMapper;
import br.edu.ifrn.chamados.model.*;
import br.edu.ifrn.chamados.repository.*;
import br.edu.ifrn.chamados.security.UsuarioAutenticado;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChamadoService {
    private final ChamadoMapper mapper;
    private final InteracaoMapper interacaoMapper;
    private final ChamadoRepository chamadoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CategoriaRepository categoriaRepository;
    private final InteracaoRepository interacaoRepository;
    private final UsuarioAutenticado autenticado;

    public Page<ChamadoResumoResponse> listar(ChamadoFiltro filtro, Pageable pageable) {
        Usuario usuario = autenticado.atual();
        if (filtro.dataInicio() != null && filtro.dataFim() != null
                && filtro.dataInicio().isAfter(filtro.dataFim())) {
            throw new DadosInvalidosException("Data inicial deve ser anterior ou igual a data final");
        }
        Long solicitanteId = filtro.solicitanteId();
        Long setorId = filtro.setorId();
        if (usuario.getTipo() == TipoUsuario.SOLICITANTE) {
            if (solicitanteId != null && !solicitanteId.equals(usuario.getId())) negarAcesso();
            solicitanteId = usuario.getId();
        } else if (usuario.getTipo() == TipoUsuario.TECNICO) {
            Long setorDoTecnico = setorDoTecnico(usuario);
            if (setorId != null && !setorId.equals(setorDoTecnico)) negarAcesso();
            setorId = setorDoTecnico;
        }
        return chamadoRepository.listar(filtro.status(), filtro.prioridade(), setorId,
                filtro.categoriaId(), solicitanteId, filtro.tecnicoId(),
                filtro.dataInicio(), filtro.dataFim(), pageable).map(mapper::toResumo);
    }

    public Page<ChamadoResumoResponse> listarPorUsuario(Long usuarioId, StatusChamado status, Pageable pageable) {
        Usuario atual = autenticado.atual();
        if (atual.getTipo() != TipoUsuario.ADMIN && !Objects.equals(atual.getId(), usuarioId)) negarAcesso();
        Usuario usuario = buscarUsuario(usuarioId);
        if (atual.getTipo() == TipoUsuario.TECNICO) {
            return chamadoRepository.listar(status, null, setorDoTecnico(atual), null, null,
                    atual.getId(), null, null, pageable).map(mapper::toResumo);
        }
        Page<Chamado> pagina = usuario.getTipo() == TipoUsuario.TECNICO
                ? chamadoRepository.listarPorTecnico(usuarioId, status, pageable)
                : chamadoRepository.listarPorSolicitante(usuarioId, status, pageable);
        return pagina.map(mapper::toResumo);
    }

    @Transactional
    @PreAuthorize("hasRole('SOLICITANTE')")
    public ChamadoResponse abrir(ChamadoRequest request) {
        Usuario solicitante = exigirPerfil(TipoUsuario.SOLICITANTE);
        Categoria categoria = categoriaRepository.findById(request.categoriaId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Categoria nao encontrada"));
        Chamado chamado = mapper.toEntity(request);
        chamado.setPrioridade(request.prioridade() == null ? Prioridade.MEDIA : request.prioridade());
        chamado.setStatus(StatusChamado.ABERTO);
        chamado.setDataAbertura(LocalDateTime.now());
        chamado.setSolicitante(solicitante);
        chamado.setCategoria(categoria);
        return mapper.toResponse(chamadoRepository.save(chamado));
    }

    public ChamadoResponse buscar(Long id) {
        Chamado chamado = buscarEntidade(id);
        validarAcesso(chamado, autenticado.atual());
        return mapper.toResponse(chamado);
    }

    @Transactional
    @PreAuthorize("hasRole('TECNICO')")
    public ChamadoResponse assumir(Long id) {
        Usuario tecnico = exigirPerfil(TipoUsuario.TECNICO);
        Chamado chamado = buscarEntidade(id);
        validarAcesso(chamado, tecnico);
        validarAberto(chamado);
        chamado.setTecnico(tecnico);
        chamado.setStatus(StatusChamado.EM_ATENDIMENTO);
        return mapper.toResponse(chamadoRepository.save(chamado));
    }

    @Transactional
    @PreAuthorize("hasRole('TECNICO')")
    public ChamadoResponse resolver(Long id, ResolverChamadoRequest request) {
        Usuario tecnico = exigirPerfil(TipoUsuario.TECNICO);
        Chamado chamado = buscarEntidade(id);
        validarAcesso(chamado, tecnico);
        if (chamado.getStatus() != StatusChamado.EM_ATENDIMENTO) {
            throw new RegraNegocioException("Apenas chamados em atendimento podem ser resolvidos");
        }
        if (chamado.getTecnico() == null || !tecnico.getId().equals(chamado.getTecnico().getId())) negarAcesso();
        if (request.solucao() == null || request.solucao().isBlank()) {
            throw new RegraNegocioException("Solucao e obrigatoria para resolver o chamado");
        }
        mapper.aplicarSolucao(request, chamado);
        chamado.setStatus(StatusChamado.RESOLVIDO);
        chamado.setDataFechamento(LocalDateTime.now());
        return mapper.toResponse(chamadoRepository.save(chamado));
    }

    @Transactional
    @PreAuthorize("hasRole('SOLICITANTE')")
    public ChamadoResponse cancelar(Long id) {
        Usuario solicitante = exigirPerfil(TipoUsuario.SOLICITANTE);
        Chamado chamado = buscarEntidade(id);
        validarAcesso(chamado, solicitante);
        validarAberto(chamado);
        chamado.setStatus(StatusChamado.CANCELADO);
        chamado.setDataFechamento(LocalDateTime.now());
        return mapper.toResponse(chamadoRepository.save(chamado));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('SOLICITANTE', 'TECNICO')")
    public InteracaoResponse registrarInteracao(Long id, InteracaoRequest request) {
        Usuario autor = autenticado.atual();
        if (autor.getTipo() == TipoUsuario.ADMIN) negarAcesso();
        Chamado chamado = buscarEntidade(id);
        validarAcesso(chamado, autor);
        boolean participante = Objects.equals(autor.getId(), chamado.getSolicitante().getId())
                || (chamado.getTecnico() != null && Objects.equals(autor.getId(), chamado.getTecnico().getId()));
        if (!participante) negarAcesso();
        if (chamado.getStatus() == StatusChamado.RESOLVIDO || chamado.getStatus() == StatusChamado.CANCELADO) {
            throw new RegraNegocioException("Chamado encerrado nao aceita novas interacoes");
        }
        Interacao interacao = interacaoMapper.toEntity(request);
        interacao.setDataHora(LocalDateTime.now());
        interacao.setChamado(chamado);
        interacao.setAutor(autor);
        chamado.getInteracoes().add(interacao);
        return interacaoMapper.toResponse(interacaoRepository.save(interacao));
    }

    private Usuario exigirPerfil(TipoUsuario tipo) {
        Usuario usuario = autenticado.atual();
        if (usuario.getTipo() != tipo) negarAcesso();
        return usuario;
    }

    private void validarAcesso(Chamado chamado, Usuario usuario) {
        if (usuario.getTipo() == TipoUsuario.ADMIN) return;
        if (usuario.getTipo() == TipoUsuario.SOLICITANTE
                && Objects.equals(usuario.getId(), chamado.getSolicitante().getId())) return;
        if (usuario.getTipo() == TipoUsuario.TECNICO
                && Objects.equals(setorDoTecnico(usuario), chamado.getCategoria().getSetor().getId())) return;
        negarAcesso();
    }

    private Long setorDoTecnico(Usuario usuario) {
        if (usuario.getSetor() == null) negarAcesso();
        return usuario.getSetor().getId();
    }

    private void negarAcesso() { throw new AccessDeniedException("Acesso negado ao chamado"); }

    private void validarAberto(Chamado chamado) {
        if (chamado.getStatus() != StatusChamado.ABERTO) {
            throw new RegraNegocioException("Esta acao exige um chamado aberto");
        }
    }

    private Chamado buscarEntidade(Long id) {
        return chamadoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Chamado nao encontrado"));
    }

    private Usuario buscarUsuario(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuario nao encontrado"));
    }
}
