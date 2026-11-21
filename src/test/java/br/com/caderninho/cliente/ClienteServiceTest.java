package br.com.caderninho.cliente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.caderninho.historico.HistoricoAlteracao;
import br.com.caderninho.historico.HistoricoRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@Transactional
@WithMockUser("mae")
class ClienteServiceTest {

    @Autowired ClienteService servico;
    @Autowired HistoricoRepository historico;

    @Test
    void buscaIgnoraAcentoEMaiuscula() {
        Cliente conceicao = servico.criar("Conceição Souza", "(11) 98765-4321", null);

        assertThat(servico.buscar("conceicao")).contains(conceicao);
        assertThat(servico.buscar("SOUZA")).contains(conceicao);
        assertThat(servico.buscar("  Concei ")).contains(conceicao);
    }

    @Test
    void excluirERestaurar() {
        Cliente maria = servico.criar("Maria", null, null);

        servico.excluir(maria.getId());
        assertThat(servico.buscar("")).doesNotContain(maria);

        servico.restaurar(maria.getId());
        assertThat(servico.buscar("")).contains(maria);

        List<String> acoes = historico.findAll().stream()
                .filter(h -> h.getEntidade().equals("Cliente") && h.getEntidadeId().equals(maria.getId()))
                .map(HistoricoAlteracao::getAcao)
                .toList();
        assertThat(acoes).containsExactly("CRIOU", "EXCLUIU", "RESTAUROU");
    }

    @Test
    void editarAtualizaDadosEGravaHistorico() {
        Cliente maria = servico.criar("Maria", null, null);

        servico.editar(maria.getId(), "Maria da Silva", "11987654321", "filha da Dona Lurdes");

        Cliente editada = servico.obter(maria.getId());
        assertThat(editada.getNome()).isEqualTo("Maria da Silva");
        assertThat(editada.getTelefone()).isEqualTo("(11) 98765-4321");
        assertThat(servico.buscar("silva")).contains(editada);
        HistoricoAlteracao linha = historico.findAll().stream()
                .filter(h -> h.getAcao().equals("EDITOU")).findFirst().orElseThrow();
        assertThat(linha.getAntes()).contains("\"Maria\"");
        assertThat(linha.getDepois()).contains("Maria da Silva");
    }

    @Test
    void listaEmOrdemAlfabetica() {
        Cliente zeca = servico.criar("Zeca", null, null);
        Cliente ana = servico.criar("Ana", null, null);

        List<Cliente> todos = servico.buscar("");
        assertThat(todos.indexOf(ana)).isLessThan(todos.indexOf(zeca));
    }

    @Test
    void nomeEmBrancoFalha() {
        assertThatThrownBy(() -> servico.criar("   ", null, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void telefoneGravadoFormatado() {
        assertThat(servico.criar("Ana", "73981235678", null).getTelefone()).isEqualTo("(73) 98123-5678");
        assertThat(servico.criar("Bia", "+55 73 8123-5678", null).getTelefone()).isEqualTo("(73) 98123-5678");
    }

    @Test
    void telefoneInvalidoFalha() {
        assertThatThrownBy(() -> servico.criar("Ana", "1234", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("WhatsApp inválido: use (DDD) 9XXXX-XXXX");

        Cliente bia = servico.criar("Bia", null, null);
        assertThatThrownBy(() -> servico.editar(bia.getId(), "Bia", "(11) 3456-7890", null))
                .hasMessage("WhatsApp inválido: use (DDD) 9XXXX-XXXX");
    }

    @Test
    void telefoneEmBrancoViraNulo() {
        assertThat(servico.criar("Ana", "  ", "").getTelefone()).isNull();
    }
}
