package br.com.caderninho.painel;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Tela inicial. Por enquanto provisória; a etapa 5 coloca o painel "Hoje" aqui. */
@Controller
public class PainelController {

    @GetMapping("/")
    public String hoje() {
        return "hoje";
    }
}
