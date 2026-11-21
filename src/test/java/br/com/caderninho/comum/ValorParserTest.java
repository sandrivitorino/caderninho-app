package br.com.caderninho.comum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ValorParserTest {

    @ParameterizedTest(name = "\"{0}\" vira {1}")
    @CsvSource(delimiter = '|', value = {
            "85        | 85.00",
            "85,5      | 85.50",
            "85,50     | 85.50",
            "1.230,00  | 1230.00",
            "R$ 85,00  | 85.00",
            "' 85.5 '  | 85.50",
            "1.230     | 1230.00",
            "R$85      | 85.00",
            "0,50      | 0.50",
    })
    void entendeFormatoBrasileiro(String digitado, String esperado) {
        assertThat(ValorParser.parse(digitado)).isEqualTo(new BigDecimal(esperado));
    }

    @ParameterizedTest(name = "\"{0}\" é inválido")
    @ValueSource(strings = {"", "  ", "abc", "0", "0,00", "-5", "85,555", "1,2,3", "R$"})
    void recusaValorInvalido(String digitado) {
        assertThatThrownBy(() -> ValorParser.parse(digitado))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Valor inválido");
    }

    @ParameterizedTest
    @NullSource
    void recusaNulo(String digitado) {
        assertThatThrownBy(() -> ValorParser.parse(digitado)).isInstanceOf(IllegalArgumentException.class);
    }
}
