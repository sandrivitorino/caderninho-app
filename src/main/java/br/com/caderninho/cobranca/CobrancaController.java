package br.com.caderninho.cobranca;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.configuracao.Configuracao;
import br.com.caderninho.configuracao.ConfiguracaoService;
import br.com.caderninho.extrato.LinkExtrato;
import br.com.caderninho.lancamento.LancamentoController;
import br.com.caderninho.lancamento.LancamentoService;
import br.com.caderninho.lancamento.Pagamento;
import br.com.caderninho.lancamento.VendaFiado;
import br.com.caderninho.saldo.ResumoCliente;
import br.com.caderninho.saldo.SaldoService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.view.RedirectView;

/**
 * Cobrança: o botão "Cobrar" abre o WhatsApp dela já na conversa do cliente, com a mensagem pronta
 * (ela só aperta enviar; nada é enviado automaticamente), e depois pergunta "Você enviou?".
 * Também o "Já cobrei → como foi?", para quando ela cobra pessoalmente.
 */
@Controller
public class CobrancaController {

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    private final ClienteService clientes;
    private final SaldoService saldos;
    private final ConfiguracaoService configuracoes;
    private final LancamentoService lancamentos;
    private final Clock relogio;

    public CobrancaController(ClienteService clientes, SaldoService saldos, ConfiguracaoService configuracoes,
                              LancamentoService lancamentos, Clock relogio) {
        this.clientes = clientes;
        this.saldos = saldos;
        this.configuracoes = configuracoes;
        this.lancamentos = lancamentos;
        this.relogio = relogio;
    }

    /**
     * Monta a mensagem e abre o WhatsApp na conversa do cliente. Não marca nada: o link do WhatsApp
     * não diz se a mensagem foi enviada, então ela confirma depois em "Você enviou?".
     * (Caminho sem JavaScript; com JavaScript o botão usa /whatsapp/link, que abre o app direto.)
     */
    @GetMapping("/clientes/{id}/whatsapp")
    public RedirectView whatsapp(@PathVariable Long id,
                                 @RequestHeader(value = "User-Agent", required = false) String aparelho,
                                 RedirectAttributes redirect) {
        Cliente cliente = clientes.obter(id);
        if (TelefoneWhatsApp.normalizar(cliente.getTelefone()).isEmpty()) {
            return voltarComAviso(id, "Adicione o WhatsApp do cliente", redirect);
        }
        Optional<String> link = linkDaCobranca(cliente, aparelho);
        if (link.isEmpty()) {
            return voltarComAviso(id, "Este cliente não deve nada", redirect);
        }
        RedirectView whatsapp = new RedirectView(link.get());
        whatsapp.setExpandUriTemplateVariables(false); // o link já vem pronto e codificado
        whatsapp.setExposeModelAttributes(false);
        return whatsapp;
    }

    /**
     * O link da cobrança, para o botão abrir o WhatsApp no próprio toque (js/cobrar.js): assim o celular
     * vai direto para a conversa, sem a página do WhatsApp com "Abrir app". Vazio (204) quando não dá
     * para cobrar; aí o botão segue o caminho normal, que mostra o aviso.
     */
    @GetMapping(value = "/clientes/{id}/whatsapp/link", produces = "text/plain;charset=UTF-8")
    @ResponseBody
    public ResponseEntity<String> linkWhatsApp(@PathVariable Long id,
                                               @RequestHeader(value = "User-Agent", required = false) String aparelho) {
        return linkDaCobranca(clientes.obter(id), aparelho)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** Link do WhatsApp com a mensagem de cobrança; vazio sem telefone válido ou sem dívida. */
    private Optional<String> linkDaCobranca(Cliente cliente, String aparelho) {
        Long id = cliente.getId();
        Optional<String> numero = TelefoneWhatsApp.normalizar(cliente.getTelefone());
        ResumoCliente resumo = saldos.resumo(id);
        if (numero.isEmpty() || resumo.saldo().signum() <= 0) {
            return Optional.empty();
        }

        // Cobra o total que o cliente deve e lista cada compra em aberto (o que já venceu e o que vai vencer).
        Map<Long, VendaFiado> vendasPorId = lancamentos.vendasDoCliente(id).stream()
                .collect(Collectors.toMap(VendaFiado::getId, Function.identity()));
        Configuracao config = configuracoes.obter();
        String link = LinkExtrato.absoluto(cliente.getTokenExtrato());
        Optional<Pagamento> pagouParte = saldos.ultimoPagamentoDaDividaAtual(id);
        String texto;
        if (pagouParte.isPresent() && config.getModeloMensagemParcial() != null) {
            // Já pagou uma parte: a mensagem reconhece o pagamento e diz quanto falta de cada item.
            Pagamento ultimo = pagouParte.get();
            texto = MensagemCobranca.montar(config.getModeloMensagemParcial(), cliente.getNome(), resumo.saldo(),
                    resumo.vencimentoMaisAntigo(), config.getChavePix(), link,
                    MensagemCobranca.listarItensParcial(resumo.emAberto(), vendasPorId),
                    ultimo.getValor(), ultimo.getData());
        } else {
            texto = MensagemCobranca.montar(config.getModeloMensagem(), cliente.getNome(), resumo.saldo(),
                    resumo.vencimentoMaisAntigo(), config.getChavePix(), link,
                    MensagemCobranca.listarItens(resumo.emAberto(), vendasPorId, LocalDate.now(relogio)));
        }
        return Optional.of(MensagemCobranca.linkWhatsApp(numero.get(), texto, aparelho));
    }

    /**
     * "Já cobrei": ela cobrou pessoalmente (ou por outro meio). Só marca "cobrado em" hoje, sem abrir o WhatsApp,
     * e volta para a tela de onde veio (Hoje ou a página do cliente).
     */
    @PostMapping("/clientes/{id}/ja-cobrei")
    public RedirectView jaCobrei(@PathVariable Long id, @RequestParam(required = false) String voltar,
                                 RedirectAttributes redirect) {
        clientes.marcarCobrado(id);
        redirect.addFlashAttribute("aviso", "Marcado como cobrado hoje ✔");
        return new RedirectView(voltarSeguro(voltar, id), true);
    }

    /** Depois de abrir o WhatsApp: "Você enviou a cobrança?". "Sim, enviei" usa o POST /ja-cobrei. */
    @GetMapping("/clientes/{id}/confirmar-envio")
    public String confirmarEnvio(@PathVariable Long id, @RequestParam(required = false) String voltar, Model model) {
        model.addAttribute("cliente", clientes.obter(id));
        model.addAttribute("voltar", voltarSeguro(voltar, id));
        return "cobranca/confirmar-envio";
    }

    // ---------- "Já cobrei → como foi?" ----------

    /** Depois de cobrar pessoalmente: "E aí, como foi?" (pagou / vai pagar outro dia / ainda não respondeu). */
    @GetMapping("/clientes/{id}/como-foi")
    public String comoFoi(@PathVariable Long id, @RequestParam(required = false) String voltar, Model model) {
        prepararComoFoi(model, clientes.obter(id), voltar, null);
        return "cobranca/como-foi";
    }

    /** "Pagou": marca a cobrança e abre o pagamento já com o cliente. */
    @PostMapping("/clientes/{id}/como-foi/pagou")
    public String comoFoiPagou(@PathVariable Long id) {
        clientes.marcarCobrado(id);
        return "redirect:/pagamentos/novo?clienteId=" + id;
    }

    /** "Vai pagar outro dia": remarca o que está vencido para o dia combinado e guarda o combinado. */
    @PostMapping("/clientes/{id}/combinado")
    public Object combinado(@PathVariable Long id,
                            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate atalho,
                            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate novaData,
                            @RequestParam(required = false) String voltar,
                            Model model, RedirectAttributes redirect) {
        LocalDate data = atalho != null ? atalho : novaData;
        try {
            if (data == null) {
                throw new IllegalArgumentException("Escolha o dia que ele vai pagar");
            }
            lancamentos.remarcarVencidos(id, data); // recusa data no passado
            clientes.registrarCombinado(id, data);
        } catch (IllegalArgumentException erro) {
            prepararComoFoi(model, clientes.obter(id), voltar, erro.getMessage());
            return "cobranca/como-foi";
        }
        redirect.addFlashAttribute("aviso", "Combinado pra " + DIA_MES.format(data) + " ✔");
        return new RedirectView(voltarSeguro(voltar, id), true);
    }

    private void prepararComoFoi(Model model, Cliente cliente, String voltar, String erro) {
        model.addAttribute("cliente", cliente);
        model.addAttribute("resumo", saldos.resumo(cliente.getId()));
        model.addAttribute("atalhos", LancamentoController.atalhos(LocalDate.now(relogio)));
        model.addAttribute("hoje", LocalDate.now(relogio));
        model.addAttribute("voltar", voltarSeguro(voltar, cliente.getId()));
        model.addAttribute("erro", erro);
    }

    /** Só aceita voltar para uma página do próprio app ("/..."), nunca para outro site ("//site.com"). */
    private static String voltarSeguro(String voltar, Long clienteId) {
        boolean valido = voltar != null && voltar.startsWith("/") && !voltar.startsWith("//");
        return valido ? voltar : "/clientes/" + clienteId;
    }

    private static RedirectView voltarComAviso(Long id, String aviso, RedirectAttributes redirect) {
        redirect.addFlashAttribute("aviso", aviso);
        return new RedirectView("/clientes/" + id, true);
    }
}
