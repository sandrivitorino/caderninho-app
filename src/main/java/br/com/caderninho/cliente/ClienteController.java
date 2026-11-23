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
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.util.MultiValueMap;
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

    private final ClienteService clientes;
    private final SaldoService saldos;
    private final LancamentoService lancamentos;
    private final Clock relogio;

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    public ClienteController(ClienteService clientes, SaldoService saldos, LancamentoService lancamentos,
                             Clock relogio) {
        this.clientes = clientes;
        this.saldos = saldos;
        this.lancamentos = lancamentos;
        this.relogio = relogio;
    }

    /** Uma linha da lista: o link muda quando ela está escolhendo o cliente de uma venda ou pagamento. */
    public record LinhaCliente(Long id, String nome, BigDecimal saldo, String link) {
    }

    /** Uma linha do histórico do cliente (venda ou pagamento), como no caderno. */
    public record Movimento(boolean venda, boolean doCaderno, LocalDate data, String titulo, LocalDate dataCobranca,
                            String forma, BigDecimal valor, String editarUrl, Instant criadoEm) {

        /** Para ordenar: a dívida do caderno é a mais antiga de todas. */
        LocalDate dataParaOrdem() {
            return doCaderno ? LocalDate.MIN : data;
        }
    }

    /** Um item que ainda falta pagar: quanto resta e, se já foi pago em parte, o valor original. */
    public record ItemAberto(Long vendaId, String titulo, LocalDate dataCobranca, BigDecimal restante,
                             BigDecimal valor, boolean parcial, boolean vencido) {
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

    /** Uma linha de "Já deve do caderno?" como foi digitada (texto, para voltar ao formulário se der erro). */
    public record LinhaCaderno(String valor, String cobranca, String descricao) {

        static LinhaCaderno vazia() {
            return new LinhaCaderno("", "", "");
        }

        boolean semValor() {
            return valor == null || valor.isBlank();
        }
    }

    /** Linha já validada, pronta para gravar. */
    private record ItemCaderno(BigDecimal valor, LocalDate cobranca, String descricao) {
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        prepararFormulario(model, null, "", "", "", List.of(LinhaCaderno.vazia()), UUID.randomUUID().toString(), null);
        return "clientes/form";
    }

    /**
     * Cria o cliente e, se ela preencheu, as dívidas que ele já tinha no caderno (quantas linhas quiser).
     * As linhas chegam como listas paralelas: cadernoValor[i], cadernoCobranca[i], cadernoDescricao[i].
     * (Lemos pelo MultiValueMap porque um @RequestParam List com um valor só, como "120,50",
     * seria quebrado na vírgula pelo Spring.)
     */
    @PostMapping
    public String criar(@RequestParam(defaultValue = "") String nome,
                        @RequestParam(required = false) String telefone,
                        @RequestParam(required = false) String observacao,
                        @RequestParam String chaveEnvio,
                        @RequestParam MultiValueMap<String, String> formulario,
                        Model model) {
        List<LinhaCaderno> linhas = linhasCaderno(formulario);
        try {
            List<ItemCaderno> itens = validar(linhas); // valida tudo antes de gravar qualquer coisa
            Cliente cliente = clientes.criar(nome, telefone, observacao);
            for (int i = 0; i < itens.size(); i++) {
                ItemCaderno item = itens.get(i);
                lancamentos.registrarDividaCaderno(cliente.getId(), item.valor(), item.cobranca(), item.descricao(),
                        chaveDoItem(chaveEnvio, i));
            }
            return "redirect:/clientes/" + cliente.getId();
        } catch (IllegalArgumentException erro) {
            prepararFormulario(model, null, nome, telefone, observacao, linhas, chaveEnvio, erro.getMessage());
            return "clientes/form";
        }
    }

    private static List<LinhaCaderno> linhasCaderno(MultiValueMap<String, String> formulario) {
        List<String> valores = formulario.getOrDefault("cadernoValor", List.of());
        List<String> cobrancas = formulario.getOrDefault("cadernoCobranca", List.of());
        List<String> descricoes = formulario.getOrDefault("cadernoDescricao", List.of());
        List<LinhaCaderno> linhas = new ArrayList<>();
        for (int i = 0; i < valores.size(); i++) {
            linhas.add(new LinhaCaderno(valores.get(i),
                    i < cobrancas.size() ? cobrancas.get(i) : "",
                    i < descricoes.size() ? descricoes.get(i) : ""));
        }
        return linhas.isEmpty() ? List.of(LinhaCaderno.vazia()) : linhas;
    }

    /** Linha sem valor é ignorada; linha com valor precisa de data. */
    private static List<ItemCaderno> validar(List<LinhaCaderno> linhas) {
        List<ItemCaderno> itens = new ArrayList<>();
        for (LinhaCaderno linha : linhas) {
            if (linha.semValor()) {
                continue;
            }
            BigDecimal valor = ValorParser.parse(linha.valor());
            if (linha.cobranca() == null || linha.cobranca().isBlank()) {
                throw new IllegalArgumentException("Informe quando vai pagar o que já deve");
            }
            LocalDate cobranca;
            try {
                cobranca = LocalDate.parse(linha.cobranca());
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Data inválida no que já deve");
            }
            itens.add(new ItemCaderno(valor, cobranca, linha.descricao()));
        }
        return itens;
    }

    /** Cada item ganha sua própria chave, derivada da chave do formulário (toque duplo não duplica). */
    private static String chaveDoItem(String chaveEnvio, int indice) {
        return UUID.nameUUIDFromBytes((chaveEnvio + ":" + indice).getBytes(StandardCharsets.UTF_8)).toString();
    }

    // ---------- Página do cliente ----------

    @GetMapping("/{id}")
    public String pagina(@PathVariable Long id, Model model) {
        Cliente cliente = clienteAtivo(id);
        model.addAttribute("cliente", cliente);
        ResumoCliente resumo = saldos.resumo(id);
        model.addAttribute("resumo", resumo);
        model.addAttribute("faltaPagar", faltaPagar(id, resumo));
        model.addAttribute("temWhatsApp", TelefoneWhatsApp.normalizar(cliente.getTelefone()).isPresent());
        model.addAttribute("linkExtrato", LinkExtrato.absoluto(cliente.getTokenExtrato()));
        model.addAttribute("movimentos", movimentos(id));
        return "clientes/pagina";
    }

    /** Só o que ainda falta pagar, na ordem em que os pagamentos vão quitando. */
    private List<ItemAberto> faltaPagar(Long clienteId, ResumoCliente resumo) {
        Map<Long, VendaFiado> porId = new java.util.HashMap<>();
        lancamentos.vendasDoCliente(clienteId).forEach(v -> porId.put(v.getId(), v));
        LocalDate hoje = LocalDate.now(relogio);
        List<ItemAberto> itens = new ArrayList<>();
        for (var aberto : resumo.emAberto()) {
            VendaFiado v = porId.get(aberto.vendaId());
            String titulo = v.isDoCaderno()
                    ? v.titulo("Do caderno")
                    : DIA_MES.format(v.getDataCompra()) + " " + v.titulo("Venda fiado");
            itens.add(new ItemAberto(v.getId(), titulo, aberto.dataCobranca(), aberto.restante(), v.getValor(),
                    aberto.restante().compareTo(v.getValor()) < 0, aberto.dataCobranca().isBefore(hoje)));
        }
        return itens;
    }

    private List<Movimento> movimentos(Long clienteId) {
        List<Movimento> lista = new ArrayList<>();
        for (VendaFiado v : lancamentos.vendasDoCliente(clienteId)) {
            String titulo = v.titulo("Venda fiado");
            lista.add(new Movimento(true, v.isDoCaderno(), v.getDataCompra(), titulo, v.getDataCobranca(), null, v.getValor(),
                    "/vendas/" + v.getId() + "/editar", v.getCriadoEm()));
        }
        for (Pagamento p : lancamentos.pagamentosDoCliente(clienteId)) {
            lista.add(new Movimento(false, false, p.getData(), "Pagamento", null, p.getForma().getRotulo(), p.getValor(),
                    "/pagamentos/" + p.getId() + "/editar", p.getCriadoEm()));
        }
        // Mais recente primeiro; no mesmo dia, o último lançado primeiro.
        lista.sort(Comparator.comparing(Movimento::dataParaOrdem)
                .thenComparing(Movimento::criadoEm, Comparator.nullsFirst(Comparator.naturalOrder()))
                .reversed());
        return lista;
    }

    // ---------- Editar e excluir ----------

    @GetMapping("/{id}/editar")
    public String editarFormulario(@PathVariable Long id, Model model) {
        Cliente c = clienteAtivo(id);
        prepararFormulario(model, id, c.getNome(), c.getTelefone(), c.getObservacao(), List.of(), null, null);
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
            prepararFormulario(model, id, nome, telefone, observacao, List.of(), null, erro.getMessage());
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
                                           List<LinhaCaderno> linhasCaderno, String chaveEnvio, String erro) {
        model.addAttribute("clienteId", id);
        model.addAttribute("nome", nome);
        model.addAttribute("telefone", telefone);
        model.addAttribute("observacao", observacao);
        model.addAttribute("linhasCaderno", linhasCaderno);
        model.addAttribute("chaveEnvio", chaveEnvio);
        model.addAttribute("erro", erro);
    }
}
