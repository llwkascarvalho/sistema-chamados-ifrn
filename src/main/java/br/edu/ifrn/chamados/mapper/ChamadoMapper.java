package br.edu.ifrn.chamados.mapper;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.InjectionStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import br.edu.ifrn.chamados.model.Chamado;
import br.edu.ifrn.chamados.dto.chamado.ChamadoRequest;
import br.edu.ifrn.chamados.dto.chamado.ChamadoResponse;
import br.edu.ifrn.chamados.dto.chamado.ChamadoResumoResponse;
import br.edu.ifrn.chamados.dto.chamado.ResolverChamadoRequest;

@Mapper(componentModel = "spring", uses = InteracaoMapper.class,
        injectionStrategy = InjectionStrategy.CONSTRUCTOR, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ChamadoMapper {
    @Mapping(target = "solicitanteId", source = "solicitante.id")
    @Mapping(target = "categoriaId", source = "categoria.id")
    @Mapping(target = "tecnicoId", source = "tecnico.id")
    @Mapping(target = "categoriaNome", source = "categoria.nome")
    @Mapping(target = "solicitanteNome", source = "solicitante.nome")
    ChamadoResponse toResponse(Chamado entity);
    List<ChamadoResponse> toResponseList(List<Chamado> entities);

    @Mapping(target = "solicitanteId", source = "solicitante.id")
    @Mapping(target = "categoriaId", source = "categoria.id")
    @Mapping(target = "tecnicoId", source = "tecnico.id")
    ChamadoResumoResponse toResumo(Chamado entity);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "dataAbertura", ignore = true)
    @Mapping(target = "dataFechamento", ignore = true)
    @Mapping(target = "solucao", ignore = true)
    @Mapping(target = "solicitante", ignore = true)
    @Mapping(target = "categoria", ignore = true)
    @Mapping(target = "tecnico", ignore = true)
    @Mapping(target = "interacoes", ignore = true)
    Chamado toEntity(ChamadoRequest request);

    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "solucao", source = "solucao")
    void aplicarSolucao(ResolverChamadoRequest request, @MappingTarget Chamado entity);
}
