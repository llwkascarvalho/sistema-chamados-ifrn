package br.edu.ifrn.chamados.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.edu.ifrn.chamados.dto.usuario.UsuarioRequest;
import br.edu.ifrn.chamados.dto.usuario.UsuarioAtualizacaoRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import br.edu.ifrn.chamados.dto.usuario.UsuarioResponse;
import br.edu.ifrn.chamados.exception.RecursoNaoEncontradoException;
import br.edu.ifrn.chamados.exception.RegraNegocioException;
import br.edu.ifrn.chamados.model.Setor;
import br.edu.ifrn.chamados.model.TipoUsuario;
import br.edu.ifrn.chamados.model.Usuario;
import br.edu.ifrn.chamados.repository.SetorRepository;
import br.edu.ifrn.chamados.repository.UsuarioRepository;
import br.edu.ifrn.chamados.mapper.UsuarioMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsuarioService {

    private final UsuarioMapper mapper;
    private final PasswordEncoder passwordEncoder;

    private final UsuarioRepository usuarioRepository;
    private final SetorRepository setorRepository;

    public Page<UsuarioResponse> listar(String nome, TipoUsuario tipo, Long setorId, Pageable pageable) {
        return usuarioRepository.listar(nome, tipo, setorId, pageable).map(mapper::toResponse);
    }

    public UsuarioResponse buscar(Long id) {
        return mapper.toResponse(buscarEntidade(id));
    }

    @Transactional
    public UsuarioResponse criar(UsuarioRequest request) {
        if (usuarioRepository.existsByEmailIgnoreCase(request.email())) {
            throw new RegraNegocioException("Email ja cadastrado");
        }
        Usuario usuario = mapper.toEntity(request);
        preencher(usuario, request);
        return mapper.toResponse(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioResponse atualizar(Long id, UsuarioRequest request) {
        Usuario usuario = buscarEntidade(id);
        if (usuarioRepository.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw new RegraNegocioException("Email ja cadastrado");
        }
        preencher(usuario, request);
        return mapper.toResponse(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioResponse atualizarParcial(Long id, UsuarioAtualizacaoRequest request) {
        Usuario usuario = buscarEntidade(id);
        if (request.email() != null && usuarioRepository.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw new RegraNegocioException("Email ja cadastrado");
        }
        if (request.setorId() != null) {
            usuario.setSetor(setorRepository.findById(request.setorId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Setor nao encontrado")));
        }
        mapper.atualizarParcial(request, usuario);
        if (request.senha() != null) usuario.setSenha(passwordEncoder.encode(request.senha()));
        return mapper.toResponse(usuarioRepository.save(usuario));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public UsuarioResponse desativar(Long id) {
        Usuario usuario = buscarEntidade(id);
        if (usuario.getTipo() != TipoUsuario.TECNICO) {
            throw new RegraNegocioException("Apenas tecnicos podem ser desativados por esta operacao");
        }
        usuario.setAtivo(false);
        return mapper.toResponse(usuarioRepository.save(usuario));
    }

    private void preencher(Usuario usuario, UsuarioRequest request) {
        if (request.tipo() == TipoUsuario.TECNICO && request.setorId() == null) {
            throw new RegraNegocioException("Tecnico deve pertencer a um setor");
        }
        Setor setor = null;
        if (request.setorId() != null) {
            setor = setorRepository.findById(request.setorId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Setor nao encontrado"));
        }
        mapper.atualizar(request, usuario);
        usuario.setSenha(passwordEncoder.encode(request.senha()));
        usuario.setSetor(setor);
    }

    private Usuario buscarEntidade(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuario nao encontrado"));
    }

}
