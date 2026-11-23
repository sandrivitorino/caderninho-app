package br.com.caderninho.lancamento;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.comum.Dinheiro;
import br.com.caderninho.comum.ValorParser;
import br.com.caderninho.saldo.SaldoService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import br.com.caderninho.saldo.ResumoCliente;
import br.com.caderninho.saldo.VendaEmAberto;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Telas de venda fiado e pagamento (novo, editar, excluir).
 * Todo POST que dá certo termina em redirect (padrão Post/Redirect/Get):
 * assim, recarregar a página não reenvia o formulário.
 */
@Controller
public class LancamentoController {

    private static final String TELA_VENDA = "lancamentos/venda";
    private static final String TELA_PAGAMENTO = "lancamentos/pagamento";
    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    private final LancamentoService lancamentos;
    private final ClienteService clientes;
    private final SaldoService saldos;
    private final Clock relogio;

    public LancamentoController(LancamentoService lancamentos, ClienteService clientes, SaldoService saldos,
                                Clock relogio) {
        this.lancamentos = lancamentos;
        this.clientes = clientes;
        this.saldos = saldos;
        this.relogio = relogio;
    }

    /** Um item que o pagamento pode quitar: "21/11 linguiça", R$ 27,34 em aberto. */
    public record ItemPagavel(Long vendaId, String titulo, String restante, boolean marcado) {
    }

    /** Botão de data pronta: "Em 7 dias", "Dia 5", "Dia 10". */
    public record Atalho(String rotulo, LocalDate data) {
    }

    // =================== Vendas fiado ===================

    @GetMapping("/vendas/nova")
    public String novaVenda(@RequestParam(required = false) Long clienteId, Model model) {
        if (clienteId == null) {
            return "redirect:/clientes?para=venda";
        }
        Cliente cliente = clienteAtivo(clienteId);
        prepararVenda(model, cliente, null, "", "", hoje(), null, UUID.randomUUID().toString(), null);
        return TELA_VENDA;
    }

    @PostMapping("/vendas")
    public String criarVenda(@RequestParam Long clienteId,
                             @RequestParam(defaultValue = "") String valor,
                             @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate dataCompra,
                             @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate dataCobranca,
                             @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate atalho,
                             @RequestParam(required = false) String descricao,
                             @RequestParam String chaveEnvio,
                             Model model) {
        Cliente cliente = clienteAtivo(clienteId);
        LocalDate cobranca = atalho != null ? atalho : dataCobranca;
        try {
            BigDecimal valorOk = ValorParser.parse(valor);
            exigirCobranca(cobranca);
            lancamentos.registrarVenda(clienteId, valorOk, dataCompra, cobranca, descricao, chaveEnvio);
            return "redirect:/clientes/" + clienteId;
        } catch (IllegalArgumentException erro) {
            prepararVenda(model, cliente, null, valor, descricao, dataCompra, cobranca, chaveEnvio, erro.getMessage());
            return TELA_VENDA;
        }
    }

    @GetMapping("/vendas/{id}/editar")
    public String editarVendaFormulario(@PathVariable Long id, Model model) {
        VendaFiado v = vendaAtiva(id);
        prepararVenda(model, clientes.obter(v.getClienteId()), id, Dinheiro.numero(v.getValor()), v.getDescricao(),
                v.getDataCompra(), v.getDataCobranca(), null, null);
        return TELA_VENDA;
    }

    @PostMapping("/vendas/{id}")
    public String editarVenda(@PathVariable Long id,
                              @RequestParam(defaultValue = "") String valor,
                              @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate dataCompra,
                              @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate dataCobranca,
                              @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate atalho,
                              @RequestParam(required = false) String descricao,
                              Model model) {
        VendaFiado venda = vendaAtiva(id);
        LocalDate cobranca = atalho != null ? atalho : dataCobranca;
        try {
            BigDecimal valorOk = ValorParser.parse(valor);
            exigirCobranca(cobranca);
            lancamentos.editarVenda(id, valorOk, dataCompra, cobranca, descricao);
            return "redirect:/clientes/" + venda.getClienteId();
        } catch (IllegalArgumentException erro) {
            prepararVenda(model, clientes.obter(venda.getClienteId()), id, valor, descricao, dataCompra, cobranca,
                    null, erro.getMessage());
            return TELA_VENDA;
        }
    }

    @PostMapping("/vendas/{id}/excluir")
    public String excluirVenda(@PathVariable Long id) {
        VendaFiado venda = lancamentos.obterVenda(id);
        lancamentos.excluirVenda(id);
        return "redirect:/clientes/" + venda.getClienteId();
    }

    private void prepararVenda(Model model, Cliente cliente, Long vendaId, String valor, String descricao,
                               LocalDate dataCompra, LocalDate dataCobranca, String chaveEnvio, String erro) {
        model.addAttribute("cliente", cliente);
        model.addAttribute("vendaId", vendaId);
        model.addAttribute("valor", valor);
        model.addAttribute("descricao", descricao);
        model.addAttribute("dataCompra", dataCompra != null ? dataCompra : hoje());
        model.addAttribute("dataCobranca", dataCobranca);
        model.addAttribute("chaveEnvio", chaveEnvio);
        model.addAttribute("atalhos", atalhos(hoje()));
        model.addAttribute("erro", erro);
    }

    /** "Em 7 dias", e o próximo dia 5 e dia 10 depois de hoje. */
    public static List<Atalho> atalhos(LocalDate hoje) {
        return List.of(
                new Atalho("Em 7 dias", hoje.plusDays(7)),
                new Atalho("Dia 5", proximoDia(hoje, 5)),
                new Atalho("Dia 10", proximoDia(hoje, 10)));
    }

    /** O próximo dia N estritamente depois de hoje (se hoje já é dia N ou passou, vai para o mês seguinte). */
    static LocalDate proximoDia(LocalDate hoje, int dia) {
        LocalDate nesteMes = hoje.withDayOfMonth(dia);
        return nesteMes.isAfter(hoje) ? nesteMes : nesteMes.plusMonths(1);
    }

    private static void exigirCobranca(LocalDate cobranca) {
        if (cobranca == null) {
            throw new IllegalArgumentException("Escolha quando vai pagar");
        }
    }

    // =================== Pagamentos ===================

    @GetMapping("/pagamentos/novo")
    public String novoPagamento(@RequestParam(required = false) Long clienteId, Model model) {
        if (clienteId == null) {
            return "redirect:/clientes?para=pagamento";
        }
        Cliente cliente = clienteAtivo(clienteId);
        BigDecimal saldo = saldos.resumo(clienteId).saldo();
        // Sugere o saldo inteiro; ela muda se o pagamento for parcial.
        String sugerido = saldo.signum() > 0 ? Dinheiro.numero(saldo) : "";
        prepararPagamento(model, cliente, null, sugerido, hoje(), FormaPagamento.DINHEIRO,
                UUID.randomUUID().toString(), Set.of(), null);
        return TELA_PAGAMENTO;
    }

    @PostMapping("/pagamentos")
    public String criarPagamento(@RequestParam Long clienteId,
                                 @RequestParam(defaultValue = "") String valor,
                                 @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate data,
                                 @RequestParam(defaultValue = "DINHEIRO") FormaPagamento forma,
                                 @RequestParam String chaveEnvio,
                                 @RequestParam(defaultValue = "false") boolean confirmouExcedente,
                                 @RequestParam(required = false) Set<Long> vendas,
                                 Model model) {
        Cliente cliente = clienteAtivo(clienteId);
        Set<Long> itens = vendas == null ? Set.of() : vendas;
        BigDecimal valorOk;
        try {
            valorOk = ValorParser.parse(valor);
        } catch (IllegalArgumentException erro) {
            prepararPagamento(model, cliente, null, valor, data, forma, chaveEnvio, itens, erro.getMessage());
            return TELA_PAGAMENTO;
        }
        try {
            lancamentos.registrarPagamento(clienteId, valorOk, data, forma, chaveEnvio, confirmouExcedente, itens);
            // Sobrou algo que já venceu? Pergunta quando cobrar o resto.
            if (saldos.resumo(clienteId).valorVencido().signum() > 0) {
                return "redirect:/clientes/" + clienteId + "/cobrar-resto";
            }
            return "redirect:/clientes/" + clienteId;
        } catch (PagamentoExcedeSaldoException excede) {
            model.addAttribute("cliente", cliente);
            model.addAttribute("saldoAtual", excede.getSaldoAtual());
            model.addAttribute("valor", valorOk);
            model.addAttribute("data", data);
            model.addAttribute("forma", forma);
            model.addAttribute("chaveEnvio", chaveEnvio);
            model.addAttribute("vendas", itens);
            return "lancamentos/confirmar-excedente";
        }
    }

    @GetMapping("/pagamentos/{id}/editar")
    public String editarPagamentoFormulario(@PathVariable Long id, Model model) {
        Pagamento p = pagamentoAtivo(id);
        prepararPagamento(model, clientes.obter(p.getClienteId()), id, Dinheiro.numero(p.getValor()), p.getData(),
                p.getForma(), null, p.getVendasQuitadas(), null);
        return TELA_PAGAMENTO;
    }

    @PostMapping("/pagamentos/{id}")
    public String editarPagamento(@PathVariable Long id,
                                  @RequestParam(defaultValue = "") String valor,
                                  @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate data,
                                  @RequestParam(defaultValue = "DINHEIRO") FormaPagamento forma,
                                  @RequestParam(required = false) Set<Long> vendas,
                                  Model model) {
        Pagamento pagamento = pagamentoAtivo(id);
        Set<Long> itens = vendas == null ? Set.of() : vendas;
        try {
            lancamentos.editarPagamento(id, ValorParser.parse(valor), data, forma, itens);
            return "redirect:/clientes/" + pagamento.getClienteId();
        } catch (IllegalArgumentException erro) {
            prepararPagamento(model, clientes.obter(pagamento.getClienteId()), id, valor, data, forma, null,
                    itens, erro.getMessage());
            return TELA_PAGAMENTO;
        }
    }

    @PostMapping("/pagamentos/{id}/excluir")
    public String excluirPagamento(@PathVariable Long id) {
        Pagamento pagamento = lancamentos.obterPagamento(id);
        lancamentos.excluirPagamento(id);
        return "redirect:/clientes/" + pagamento.getClienteId();
    }

    private void prepararPagamento(Model model, Cliente cliente, Long pagamentoId, String valor, LocalDate data,
                                   FormaPagamento forma, String chaveEnvio, Set<Long> marcados, String erro) {
        model.addAttribute("itens", itensPagaveis(cliente.getId(), pagamentoId, marcados));
        // Quanto ele deve sem contar este pagamento: base do aviso "vai continuar devendo".
        BigDecimal saldoAntes = pagamentoId == null
                ? saldos.resumo(cliente.getId()).saldo()
                : saldos.resumoSemPagamento(cliente.getId(), pagamentoId).saldo();
        model.addAttribute("saldoAntes", Dinheiro.numero(saldoAntes));
        model.addAttribute("cliente", cliente);
        model.addAttribute("pagamentoId", pagamentoId);
        model.addAttribute("saldo", saldos.resumo(cliente.getId()).saldo());
        model.addAttribute("valor", valor);
        model.addAttribute("data", data != null ? data : hoje());
        model.addAttribute("forma", forma != null ? forma : FormaPagamento.DINHEIRO);
        model.addAttribute("formas", FormaPagamento.values());
        model.addAttribute("chaveEnvio", chaveEnvio);
        model.addAttribute("erro", erro);
    }

    /**
     * O que o cliente deve, item por item, para ela marcar o que está sendo pago.
     * Na edição, calcula sem o próprio pagamento: assim os itens que ele quitou aparecem (marcados).
     */
    private List<ItemPagavel> itensPagaveis(Long clienteId, Long pagamentoId, Set<Long> marcados) {
        ResumoCliente resumo = pagamentoId == null
                ? saldos.resumo(clienteId)
                : saldos.resumoSemPagamento(clienteId, pagamentoId);
        Map<Long, VendaFiado> porId = lancamentos.vendasDoCliente(clienteId).stream()
                .collect(Collectors.toMap(VendaFiado::getId, Function.identity()));
        List<ItemPagavel> itens = new ArrayList<>();
        for (VendaEmAberto aberto : resumo.emAberto()) {
            VendaFiado v = porId.get(aberto.vendaId());
            String titulo = v.isDoCaderno()
                    ? v.titulo("Do caderno")
                    : DIA_MES.format(v.getDataCompra()) + " " + v.titulo("Venda fiado");
            itens.add(new ItemPagavel(v.getId(), titulo, Dinheiro.numero(aberto.restante()),
                    marcados.contains(v.getId())));
        }
        return itens;
    }

    // =================== Cobrar o resto ===================

    /** Depois de um pagamento que não quitou o que estava vencido: "Cobrar o resto em". */
    @GetMapping("/clientes/{id}/cobrar-resto")
    public String cobrarRestoFormulario(@PathVariable Long id, Model model) {
        Cliente cliente = clienteAtivo(id);
        BigDecimal faltando = saldos.resumo(id).valorVencido();
        if (faltando.signum() <= 0) {
            return "redirect:/clientes/" + id;
        }
        prepararCobrarResto(model, cliente, faltando, null);
        return "lancamentos/cobrar-resto";
    }

    @PostMapping("/clientes/{id}/cobrar-resto")
    public String cobrarResto(@PathVariable Long id,
                              @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate atalho,
                              @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate novaData,
                              Model model) {
        Cliente cliente = clienteAtivo(id);
        try {
            LocalDate data = atalho != null ? atalho : novaData;
            if (data == null) {
                throw new IllegalArgumentException("Escolha quando cobrar");
            }
            lancamentos.remarcarVencidos(id, data);
            return "redirect:/clientes/" + id;
        } catch (IllegalArgumentException erro) {
            prepararCobrarResto(model, cliente, saldos.resumo(id).valorVencido(), erro.getMessage());
            return "lancamentos/cobrar-resto";
        }
    }

    private void prepararCobrarResto(Model model, Cliente cliente, BigDecimal faltando, String erro) {
        model.addAttribute("cliente", cliente);
        model.addAttribute("faltando", faltando);
        model.addAttribute("atalhos", atalhos(hoje()));
        model.addAttribute("hoje", hoje());
        model.addAttribute("erro", erro);
    }

    // =================== Apoio ===================

    private LocalDate hoje() {
        return LocalDate.now(relogio);
    }

    private Cliente clienteAtivo(Long id) {
        Cliente cliente = clientes.obter(id);
        if (cliente.isExcluido()) {
            throw new NoSuchElementException("Cliente excluído: " + id);
        }
        return cliente;
    }

    private VendaFiado vendaAtiva(Long id) {
        VendaFiado venda = lancamentos.obterVenda(id);
        if (venda.isExcluida()) {
            throw new NoSuchElementException("Venda excluída: " + id);
        }
        return venda;
    }

    private Pagamento pagamentoAtivo(Long id) {
        Pagamento pagamento = lancamentos.obterPagamento(id);
        if (pagamento.isExcluido()) {
            throw new NoSuchElementException("Pagamento excluído: " + id);
        }
        return pagamento;
    }
}
