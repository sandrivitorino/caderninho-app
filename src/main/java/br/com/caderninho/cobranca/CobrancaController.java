package br.com.caderninho.cobranca;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.configuracao.Configuracao;
import br.com.caderninho.configuracao.ConfiguracaoService;
import br.com.caderninho.extrato.LinkExtrato;
import br.com.caderninho.saldo.ResumoCliente;
import br.com.caderninho.saldo.SaldoService;
import br.com.caderninho.lancamento.LancamentoService;
import br.com.caderninho.lancamento.Pagamento;
import br.com.caderninho.lancamento.VendaFiado;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.view.RedirectView;

/**
 * Botão "Cobrar": marca a hora da cobrança e abre o WhatsApp dela já na conversa do cliente,
 * com a mensagem pronta. Ela só aperta enviar. (Nada é enviado automaticamente.)
 */
@Controller
public class CobrancaController {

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

    @PostMapping("/clientes/{id}/cobrar")
    public RedirectView cobrar(@PathVariable Long id, RedirectAttributes redirect) {
        Cliente cliente = clientes.obter(id);
        Optional<String> numero = TelefoneWhatsApp.normalizar(cliente.getTelefone());
        if (numero.isEmpty()) {
            return voltarComAviso(id, "Adicione o WhatsApp do cliente", redirect);
        }
        ResumoCliente resumo = saldos.resumo(id);
        if (resumo.saldo().signum() <= 0) {
            return voltarComAviso(id, "Este cliente não deve nada", redirect);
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

        clientes.marcarCobrado(id);

        RedirectView whatsapp = new RedirectView(MensagemCobranca.linkWhatsApp(numero.get(), texto));
        whatsapp.setExpandUriTemplateVariables(false); // o link já vem pronto e codificado
        whatsapp.setExposeModelAttributes(false);
        return whatsapp;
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
        // Só aceita voltar para uma página do próprio app ("/..."), nunca para outro site ("//site.com").
        boolean voltarValido = voltar != null && voltar.startsWith("/") && !voltar.startsWith("//");
        return new RedirectView(voltarValido ? voltar : "/clientes/" + id, true);
    }

    private static RedirectView voltarComAviso(Long id, String aviso, RedirectAttributes redirect) {
        redirect.addFlashAttribute("aviso", aviso);
        return new RedirectView("/clientes/" + id, true);
    }
}
