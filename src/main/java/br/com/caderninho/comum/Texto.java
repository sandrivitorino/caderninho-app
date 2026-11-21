package br.com.caderninho.comum;

import java.text.Normalizer;
import java.util.Locale;

/** Utilitários de texto. */
public final class Texto {

    private Texto() {
    }

    /**
     * Deixa o texto no formato usado na busca: minúsculo, sem acentos e com espaços simples.
     * Ex.: "  Conceição  da SILVA " vira "conceicao da silva".
     */
    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        // NFD separa a letra do acento ("ç" vira "c" + "¸"); \p{M} remove os acentos soltos.
        String semAcento = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcento.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }
}
