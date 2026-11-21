package br.com.caderninho.cliente;

import br.com.caderninho.cobranca.TelefoneWhatsApp;
import br.com.caderninho.comum.ValorParser;
import br.com.caderninho.extrato.LinkExtrato;
import br.com.caderninho.lancamento.LancamentoService;
import br.com.caderninho.lancamento.Pagamento;
import br.com.caderninho.lancamento.VendaFiado;
import br.com.caderninho.saldo.ResumoCliente;
import br.com.caderninho.saldo.SaldoService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Telas de clientes: lista com busca, cadastro, página do cliente, edição e exclusão. */
@Controller
@RequestMapping("/clientes")
public class ClienteController {

    private static final String SALDO_ANTERIOR = "Saldo anterior";

    private final ClienteService clientes;
    private final SaldoService saldos;
    private final LancamentoService lancamentos;
    private final Clock relogio;

    public ClienteController(ClienteService clientes, SaldoService saldos, LancamentoService lancamentos, Clock relogio) {
        this.clientes = clientes;
        this.saldos = saldos;
        this.lancamentos = lancamentos;
        this.relogio = relogio;
    }

    /** Uma linha da lista: o link muda quando ela está escolhendo o cliente de uma venda ou pagamento. */
    public record LinhaCliente(Long id, String nome, BigDecimal saldo, String link) {
    }

    /** Uma linha do histórico do cliente (venda ou pagamento), como no caderno. */
    public record Movimento(boolean venda, LocalDate data, String titulo, LocalDate dataCobranca, String forma,
                            BigDecimal valor, String editarUrl, Instant criadoEm) {
    }

    // ---------- Lista ----------

    @GetMapping
    public String lista(@RequestParam(required = false) String q,
                        @RequestParam(required = false) String para,
                        Model model) {
        String destino = "venda".equals(para) || "pagamento".equals(para) ? para : null;
        Map<Cliente, ResumoCliente> resumos = saldos.resumosDeTodos();
        List<LinhaCliente> linhas = clientes.buscar(q).stream()
                .map(c -> new LinhaCliente(c.getId(), c.getNome(),
                        resumos.containsKey(c) ? resumos.get(c).saldo() : BigDecimal.ZERO,
                        link(c.getId(), destino)))
                .toList();
        model.addAttribute("linhas", linhas);
        model.addAttribute("q", q);
        model.addAttribute("para", destino);
        return "clientes/lista";
    }

    private static String link(Long id, String destino) {
        if ("venda".equals(destino)) {
            return "/vendas/nova?clienteId=" + id;
        }
        if ("pagamento".equals(destino)) {
            return "/pagamentos/novo?clienteId=" + id;
        }
        return "/clientes/" + id;
    }

    // ---------- Novo cliente ----------

    @GetMapping("/novo")
    public String novo(Model model) {
        prepararFormulario(model, null, "", "", "", "", null, UUID.randomUUID().toString(), null);
        return "clientes/form";
    }

    @PostMapping
    public String criar(@RequestParam(defaultValue = "") String nome,
                        @RequestParam(required = false) String telefone,
                        @RequestParam(required = false) String observacao,
                        @RequestParam(required = false) String saldoAnterior,
                        @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate saldoAnteriorCobranca,
                        @RequestParam String chaveEnvio,
                        Model model) {
        try {
            // Valida tudo antes de gravar qualquer coisa.
            BigDecimal valorAnterior = null;
            if (saldoAnterior != null && !saldoAnterior.isBlank()) {
                valorAnterior = ValorParser.parse(saldoAnterior);
                if (saldoAnteriorCobranca == null) {
                    throw new IllegalArgumentException("Informe quando vai pagar o saldo anterior");
                }
            }
            Cliente cliente = clientes.criar(nome, telefone, observacao);
            if (valorAnterior != null) {
                lancamentos.registrarVenda(cliente.getId(), valorAnterior, LocalDate.now(relogio),
                        saldoAnteriorCobranca, SALDO_ANTERIOR, chaveEnvio);
            }
            return "redirect:/clientes/" + cliente.getId();
        } catch (IllegalArgumentException erro) {
            prepararFormulario(model, null, nome, telefone, observacao, saldoAnterior, saldoAnteriorCobranca,
                    chaveEnvio, erro.getMessage());
            return "clientes/form";
        }
    }

    // ---------- Página do cliente ----------

    @GetMapping("/{id}")
    public String pagina(@PathVariable Long id, Model model) {
        Cliente cliente = clienteAtivo(id);
        model.addAttribute("cliente", cliente);
        model.addAttribute("resumo", saldos.resumo(id));
        model.addAttribute("temWhatsApp", TelefoneWhatsApp.normalizar(cliente.getTelefone()).isPresent());
        model.addAttribute("linkExtrato", LinkExtrato.absoluto(cliente.getTokenExtrato()));
        model.addAttribute("movimentos", movimentos(id));
        return "clientes/pagina";
    }

    private List<Movimento> movimentos(Long clienteId) {
        List<Movimento> lista = new ArrayList<>();
        for (VendaFiado v : lancamentos.vendasDoCliente(clienteId)) {
            String titulo = v.getDescricao() == null ? "Venda fiado" : v.getDescricao();
            lista.add(new Movimento(true, v.getDataCompra(), titulo, v.getDataCobranca(), null, v.getValor(),
                    "/vendas/" + v.getId() + "/editar", v.getCriadoEm()));
        }
        for (Pagamento p : lancamentos.pagamentosDoCliente(clienteId)) {
            lista.add(new Movimento(false, p.getData(), "Pagamento", null, p.getForma().getRotulo(), p.getValor(),
                    "/pagamentos/" + p.getId() + "/editar", p.getCriadoEm()));
        }
        // Mais recente primeiro; no mesmo dia, o último lançado primeiro.
        lista.sort(Comparator.comparing(Movimento::data)
                .thenComparing(Movimento::criadoEm, Comparator.nullsFirst(Comparator.naturalOrder()))
                .reversed());
        return lista;
    }

    // ---------- Editar e excluir ----------

    @GetMapping("/{id}/editar")
    public String editarFormulario(@PathVariable Long id, Model model) {
        Cliente c = clienteAtivo(id);
        prepararFormulario(model, id, c.getNome(), c.getTelefone(), c.getObservacao(), null, null, null, null);
        return "clientes/form";
    }

    @PostMapping("/{id}")
    public String editar(@PathVariable Long id,
                         @RequestParam(defaultValue = "") String nome,
                         @RequestParam(required = false) String telefone,
                         @RequestParam(required = false) String observacao,
                         Model model) {
        try {
            clientes.editar(id, nome, telefone, observacao);
            return "redirect:/clientes/" + id;
        } catch (IllegalArgumentException erro) {
            prepararFormulario(model, id, nome, telefone, observacao, null, null, null, erro.getMessage());
            return "clientes/form";
        }
    }

    @PostMapping("/{id}/novo-link-extrato")
    public String novoLinkExtrato(@PathVariable Long id, RedirectAttributes redirect) {
        clientes.novoLinkExtrato(id);
        redirect.addFlashAttribute("aviso", "Novo link criado. O link antigo não funciona mais.");
        return "redirect:/clientes/" + id;
    }

    @PostMapping("/{id}/excluir")
    public String excluir(@PathVariable Long id) {
        clientes.excluir(id);
        return "redirect:/clientes";
    }

    // ---------- Apoio ----------

    private Cliente clienteAtivo(Long id) {
        Cliente cliente = clientes.obter(id);
        if (cliente.isExcluido()) {
            throw new NoSuchElementException("Cliente excluído: " + id);
        }
        return cliente;
    }

    private static void prepararFormulario(Model model, Long id, String nome, String telefone, String observacao,
                                           String saldoAnterior, LocalDate saldoAnteriorCobranca, String chaveEnvio,
                                           String erro) {
        model.addAttribute("clienteId", id);
        model.addAttribute("nome", nome);
        model.addAttribute("telefone", telefone);
        model.addAttribute("observacao", observacao);
        model.addAttribute("saldoAnterior", saldoAnterior);
        model.addAttribute("saldoAnteriorCobranca", saldoAnteriorCobranca);
        model.addAttribute("chaveEnvio", chaveEnvio);
        model.addAttribute("erro", erro);
    }
}
