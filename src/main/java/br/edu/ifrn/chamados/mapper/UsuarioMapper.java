package br.edu.ifrn.chamados.mapper;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.InheritConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import br.edu.ifrn.chamados.model.Usuario;
import br.edu.ifrn.chamados.dto.auth.RegistrarRequest;
import br.edu.ifrn.chamados.dto.usuario.UsuarioAtualizacaoRequest;
import br.edu.ifrn.chamados.dto.usuario.UsuarioRequest;
import br.edu.ifrn.chamados.dto.usuario.UsuarioResponse;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UsuarioMapper {
    @Mapping(target = "setorId", source = "setor.id")
    UsuarioResponse toResponse(Usuario entity);
    List<UsuarioResponse> toResponseList(List<Usuario> entities);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "nome", source = "nome")
    @Mapping(target = "email", source = "email")
    @Mapping(target = "matricula", source = "matricula")
    @Mapping(target = "tipo", source = "tipo")
    @Mapping(target = "senha", ignore = true)
    @Mapping(target = "ativo", ignore = true)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "setor", ignore = true)
    Usuario toEntity(UsuarioRequest request);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "nome", source = "nome")
    @Mapping(target = "email", source = "email")
    @Mapping(target = "matricula", source = "matricula")
    @Mapping(target = "senha", ignore = true)
    @Mapping(target = "tipo", ignore = true)
    Usuario registrar(RegistrarRequest request);

    @BeanMapping(ignoreByDefault = true, nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "nome", source = "nome")
    @Mapping(target = "email", source = "email")
    @Mapping(target = "matricula", source = "matricula")
    @Mapping(target = "senha", ignore = true)
    void atualizarParcial(UsuarioAtualizacaoRequest request, @MappingTarget Usuario entity);

    @InheritConfiguration(name = "toEntity")
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void atualizar(UsuarioRequest request, @MappingTarget Usuario entity);
}
