package br.com.caderninho.configuracao;

import java.util.stream.IntStream;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Tela "Ajustes". */
@Controller
public class ConfiguracaoController {

    private final ConfiguracaoService configuracoes;

    public ConfiguracaoController(ConfiguracaoService configuracoes) {
        this.configuracoes = configuracoes;
    }

    @GetMapping("/configuracoes")
    public String tela(Model model) {
        Configuracao c = configuracoes.obter();
        preparar(model, c.getChavePix(), c.getModeloMensagem(), c.getModeloMensagemParcial(),
                c.getHoraNotificacao(), null);
        return "configuracoes";
    }

    @PostMapping("/configuracoes")
    public String salvar(@RequestParam(required = false) String chavePix,
                         @RequestParam(defaultValue = "") String modeloMensagem,
                         @RequestParam(required = false) String modeloMensagemParcial,
                         @RequestParam int horaNotificacao,
                         Model model,
                         RedirectAttributes redirect) {
        try {
            configuracoes.salvar(chavePix, modeloMensagem, modeloMensagemParcial, horaNotificacao);
            redirect.addFlashAttribute("aviso", "Ajustes salvos ✔");
            return "redirect:/configuracoes";
        } catch (IllegalArgumentException erro) {
            preparar(model, chavePix, modeloMensagem, modeloMensagemParcial, horaNotificacao, erro.getMessage());
            return "configuracoes";
        }
    }

    private static void preparar(Model model, String chavePix, String modelo, String modeloParcial, int hora,
                                 String erro) {
        model.addAttribute("chavePix", chavePix);
        model.addAttribute("modeloMensagem", modelo);
        model.addAttribute("modeloMensagemParcial", modeloParcial);
        model.addAttribute("horaNotificacao", hora);
        model.addAttribute("horas", IntStream.rangeClosed(ConfiguracaoService.HORA_MINIMA, ConfiguracaoService.HORA_MAXIMA)
                .boxed().toList());
        model.addAttribute("erro", erro);
    }
}
