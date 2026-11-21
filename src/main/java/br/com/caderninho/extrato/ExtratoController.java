package br.com.caderninho.extrato;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteRepository;
import br.com.caderninho.lancamento.LancamentoService;
import br.com.caderninho.saldo.SaldoService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Extrato público do cliente: /e/{token}, sem login e só para leitura.
 * O token é longo e aleatório, então só quem recebeu o link consegue abrir.
 * Mostra só o primeiro nome, o saldo e os lançamentos; nada de telefone, observação ou links do sistema.
 */
@Controller
public class ExtratoController {

    private final ClienteRepository clientes;
    private final LancamentoService lancamentos;
    private final SaldoService saldos;

    public ExtratoController(ClienteRepository clientes, LancamentoService lancamentos, SaldoService saldos) {
        this.clientes = clientes;
        this.lancamentos = lancamentos;
        this.saldos = saldos;
    }

    /** Uma linha do extrato. */
    public record Linha(LocalDate data, String descricao, boolean compra, boolean doCaderno, java.math.BigDecimal valor) {

        /** A dívida do caderno é a mais antiga: fica no fim da lista (mais recente primeiro). */
        LocalDate dataParaOrdem() {
            return doCaderno ? LocalDate.MIN : data;
        }
    }

    @GetMapping("/e/{token}")
    public String extrato(@PathVariable String token, Model model) {
        Cliente cliente = clientes.findByTokenExtrato(token)
                .filter(c -> !c.isExcluido())
                .orElseThrow(() -> new NoSuchElementException("Extrato não encontrado"));

        List<Linha> linhas = new ArrayList<>();
        lancamentos.vendasDoCliente(cliente.getId()).forEach(v -> linhas.add(new Linha(v.getDataCompra(),
                v.tituloParaCliente("Compra"), true, v.isDoCaderno(), v.getValor())));
        lancamentos.pagamentosDoCliente(cliente.getId()).forEach(p -> linhas.add(new Linha(p.getData(),
                "Pagamento (" + p.getForma().getRotulo() + ")", false, false, p.getValor())));
        linhas.sort(Comparator.comparing(Linha::dataParaOrdem).reversed());

        model.addAttribute("primeiroNome", cliente.getNome().split("\\s+")[0]);
        model.addAttribute("resumo", saldos.resumo(cliente.getId()));
        model.addAttribute("linhas", linhas);
        return "extrato";
    }
}
