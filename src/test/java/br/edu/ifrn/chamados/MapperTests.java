package br.edu.ifrn.chamados;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import br.edu.ifrn.chamados.mapper.*;
import br.edu.ifrn.chamados.dto.setor.SetorRequest;
import br.edu.ifrn.chamados.dto.chamado.ChamadoRequest;
import br.edu.ifrn.chamados.model.*;

class MapperTests {
    @Test
    void deveAtualizarParcialmenteSemApagarCamposOmitidos() {
        var setor = new Setor();
        setor.setId(10L); setor.setNome("Original"); setor.setSigla("TI");
        new SetorMapperImpl().atualizar(new SetorRequest("Novo", null), setor);
        assertEquals(10L, setor.getId());
        assertEquals("Novo", setor.getNome());
        assertEquals("TI", setor.getSigla());
    }

    @Test
    void deveAchatarRelacionamentosEConverterLista() {
        var categoria = new Categoria(); categoria.setNome("Rede");
        var usuario = new Usuario(); usuario.setNome("Ana");
        var chamado = new Chamado(); chamado.setCategoria(categoria); chamado.setSolicitante(usuario);
        var mapper = new ChamadoMapperImpl(new InteracaoMapperImpl());
        var response = mapper.toResponseList(List.of(chamado)).getFirst();
        assertEquals("Rede", response.categoriaNome());
        assertEquals("Ana", response.solicitanteNome());
        assertNull(response.tecnicoId());
    }

    @Test
    void naoDevePreencherEstadoEDatasPeloMapperDeEntrada() {
        var mapper = new ChamadoMapperImpl(new InteracaoMapperImpl());
        var entity = mapper.toEntity(new ChamadoRequest("Rede", "Falha", "Lab", null, 1L, 1L));
        assertNull(entity.getId()); assertNull(entity.getStatus()); assertNull(entity.getDataAbertura());
        assertEquals("Rede", entity.getTitulo());
    }
}
