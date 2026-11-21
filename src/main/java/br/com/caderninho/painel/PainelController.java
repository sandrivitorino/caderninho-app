package br.com.caderninho.painel;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Tela inicial "Hoje": dinheiro na rua, recebido no mês e quem está vencido. */
@Controller
public class PainelController {

    private final PainelService painel;
    private final Clock relogio;

    public PainelController(PainelService painel, Clock relogio) {
        this.painel = painel;
        this.relogio = relogio;
    }

    @GetMapping("/")
    public String hoje(Model model) {
        model.addAttribute("painel", painel.montar());
        model.addAttribute("mes", LocalDate.now(relogio).getMonth().getDisplayName(TextStyle.FULL, Locale.of("pt", "BR")));
        return "hoje";
    }
}
