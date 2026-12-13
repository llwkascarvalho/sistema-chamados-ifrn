package br.edu.ifrn.chamados.mapper;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.InheritConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import br.edu.ifrn.chamados.model.Categoria;
import br.edu.ifrn.chamados.dto.categoria.CategoriaRequest;
import br.edu.ifrn.chamados.dto.categoria.CategoriaResponse;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CategoriaMapper {
    @Mapping(target = "setorId", source = "setor.id")
    CategoriaResponse toResponse(Categoria entity);
    List<CategoriaResponse> toResponseList(List<Categoria> entities);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "setor", ignore = true)
    Categoria toEntity(CategoriaRequest request);

    @InheritConfiguration(name = "toEntity")
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void atualizar(CategoriaRequest request, @MappingTarget Categoria entity);
}
