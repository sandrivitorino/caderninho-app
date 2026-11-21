package br.com.caderninho.historico;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@Transactional
class HistoricoServiceTest {

    @Autowired HistoricoService historico;
    @Autowired HistoricoRepository repositorio;

    @Test
    @WithMockUser("mae")
    void gravaAntesDepoisEUsuario() {
        Map<String, Object> antes = Map.of("valor", new BigDecimal("100.00"));
        Map<String, Object> depois = Map.of("valor", new BigDecimal("120.00"));

        historico.registrar("VendaFiado", 1L, "EDITOU", antes, depois);

        List<HistoricoAlteracao> linhas = repositorio.findAll();
        assertThat(linhas).hasSize(1);
        HistoricoAlteracao linha = linhas.get(0);
        assertThat(linha.getUsuario()).isEqualTo("mae");
        assertThat(linha.getEntidade()).isEqualTo("VendaFiado");
        assertThat(linha.getEntidadeId()).isEqualTo(1L);
        assertThat(linha.getAcao()).isEqualTo("EDITOU");
        assertThat(linha.getAntes()).contains("100.00");
        assertThat(linha.getDepois()).contains("120.00");
        assertThat(linha.getQuando()).isNotNull();
    }

    @Test
    @WithMockUser("mae")
    void criacaoNaoTemAntes() {
        historico.registrar("Cliente", 7L, "CRIOU", null, Map.of("nome", "Maria"));

        HistoricoAlteracao linha = repositorio.findAll().get(0);
        assertThat(linha.getAntes()).isNull();
        assertThat(linha.getDepois()).contains("Maria");
    }
}
