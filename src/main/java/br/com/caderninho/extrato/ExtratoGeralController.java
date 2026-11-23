package br.com.caderninho.extrato;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Aba "Extrato": tudo o que foi vendido fiado e recebido, de todos os clientes. */
@Controller
public class ExtratoGeralController {

    private final ExtratoGeralService extrato;

    public ExtratoGeralController(ExtratoGeralService extrato) {
        this.extrato = extrato;
    }

    @GetMapping("/extrato")
    public String extrato(@RequestParam(required = false) String periodo, Model model) {
        model.addAttribute("extrato", extrato.montar(Periodo.doParametro(periodo)));
        model.addAttribute("periodos", Periodo.values());
        return "extrato-geral";
    }
}
