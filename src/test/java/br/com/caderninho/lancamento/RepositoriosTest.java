package br.com.caderninho.lancamento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles({"dev", "test"})
@Transactional
class RepositoriosTest {

    @Autowired ClienteRepository clientes;
    @Autowired VendaFiadoRepository vendas;
    @Autowired PagamentoRepository pagamentos;

    private VendaFiado venda(Cliente cliente, String chave) {
        return new VendaFiado(cliente.getId(), new BigDecimal("100.00"), "2kg alcatra",
                LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 27), chave);
    }

    @Test
    void excluidosNaoAparecem() {
        Cliente cliente = clientes.save(new Cliente("Maria", "11987654321", null));
        vendas.save(venda(cliente, UUID.randomUUID().toString()));
        VendaFiado excluida = vendas.save(venda(cliente, UUID.randomUUID().toString()));
        excluida.setExcluidoEm(Instant.now());
        vendas.saveAndFlush(excluida);

        assertThat(vendas.findByClienteIdAndExcluidoEmIsNull(cliente.getId())).hasSize(1);
    }

    @Test
    void chaveEnvioDuplicadaFalha() {
        Cliente cliente = clientes.save(new Cliente("Maria", null, null));
        String chave = UUID.randomUUID().toString();
        vendas.saveAndFlush(venda(cliente, chave));

        assertThatThrownBy(() -> vendas.saveAndFlush(venda(cliente, chave)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void pagamentoExcluidoNaoAparece() {
        Cliente cliente = clientes.save(new Cliente("Maria", null, null));
        pagamentos.save(new Pagamento(cliente.getId(), new BigDecimal("30.00"), LocalDate.of(2026, 11, 20),
                FormaPagamento.PIX, UUID.randomUUID().toString()));
        Pagamento excluido = pagamentos.save(new Pagamento(cliente.getId(), new BigDecimal("10.00"),
                LocalDate.of(2026, 11, 20), FormaPagamento.DINHEIRO, UUID.randomUUID().toString()));
        excluido.setExcluidoEm(Instant.now());
        pagamentos.saveAndFlush(excluido);

        assertThat(pagamentos.findByClienteIdAndExcluidoEmIsNull(cliente.getId())).hasSize(1);
    }

    @Test
    void clienteGuardaNomeDeBuscaETokenDeExtrato() {
        Cliente cliente = clientes.saveAndFlush(new Cliente("Conceição Souza", null, null));

        assertThat(cliente.getNomeBusca()).isEqualTo("conceicao souza");
        assertThat(clientes.findByTokenExtrato(cliente.getTokenExtrato())).contains(cliente);
        assertThat(clientes.findByNomeBuscaContainingAndExcluidoEmIsNull("souza")).contains(cliente);
    }
}
