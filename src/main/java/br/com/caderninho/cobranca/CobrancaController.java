package br.com.caderninho.cobranca;

import br.com.caderninho.cliente.Cliente;
import br.com.caderninho.cliente.ClienteService;
import br.com.caderninho.configuracao.Configuracao;
import br.com.caderninho.configuracao.ConfiguracaoService;
import br.com.caderninho.extrato.LinkExtrato;
import br.com.caderninho.saldo.ResumoCliente;
import br.com.caderninho.saldo.SaldoService;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    public CobrancaController(ClienteService clientes, SaldoService saldos, ConfiguracaoService configuracoes) {
        this.clientes = clientes;
        this.saldos = saldos;
        this.configuracoes = configuracoes;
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

        // Cobra o que já venceu; se nada venceu ainda, lembra do saldo todo.
        BigDecimal valor = resumo.valorVencido().signum() > 0 ? resumo.valorVencido() : resumo.saldo();
        Configuracao config = configuracoes.obter();
        String texto = MensagemCobranca.montar(config.getModeloMensagem(), cliente.getNome(), valor,
                resumo.vencimentoMaisAntigo(), config.getChavePix(), LinkExtrato.absoluto(cliente.getTokenExtrato()));

        clientes.marcarCobrado(id);

        RedirectView whatsapp = new RedirectView(MensagemCobranca.linkWhatsApp(numero.get(), texto));
        whatsapp.setExpandUriTemplateVariables(false); // o link já vem pronto e codificado
        whatsapp.setExposeModelAttributes(false);
        return whatsapp;
    }

    private static RedirectView voltarComAviso(Long id, String aviso, RedirectAttributes redirect) {
        redirect.addFlashAttribute("aviso", aviso);
        return new RedirectView("/clientes/" + id, true);
    }
}
