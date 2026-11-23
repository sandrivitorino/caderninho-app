package br.com.caderninho.configuracao;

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
        preparar(model, c.getChavePix(), c.getModeloMensagem(), c.getModeloMensagemParcial(), null);
        return "configuracoes";
    }

    @PostMapping("/configuracoes")
    public String salvar(@RequestParam(required = false) String chavePix,
                         @RequestParam(defaultValue = "") String modeloMensagem,
                         @RequestParam(required = false) String modeloMensagemParcial,
                         Model model,
                         RedirectAttributes redirect) {
        try {
            configuracoes.salvar(chavePix, modeloMensagem, modeloMensagemParcial);
            redirect.addFlashAttribute("aviso", "Ajustes salvos ✔");
            return "redirect:/configuracoes";
        } catch (IllegalArgumentException erro) {
            preparar(model, chavePix, modeloMensagem, modeloMensagemParcial, erro.getMessage());
            return "configuracoes";
        }
    }

    private static void preparar(Model model, String chavePix, String modelo, String modeloParcial, String erro) {
        model.addAttribute("chavePix", chavePix);
        model.addAttribute("modeloMensagem", modelo);
        model.addAttribute("modeloMensagemParcial", modeloParcial);
        model.addAttribute("erro", erro);
    }
}
