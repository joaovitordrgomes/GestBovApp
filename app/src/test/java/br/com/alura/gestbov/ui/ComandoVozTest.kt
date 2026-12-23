package br.com.alura.gestbov.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ComandoVozTest {
    @Test fun brincoComPalavraAntes() =
        assertEquals(listOf(ComandoVoz.Brinco("422")), interpretarComandoVoz("Preencher brinco 422"))

    @Test fun brincoDigitoADigito() =
        assertEquals(listOf(ComandoVoz.Brinco("422")), interpretarComandoVoz("brinco quatro dois dois"))

    @Test fun brincoPorExtenso() =
        assertEquals(listOf(ComandoVoz.Brinco("1020")), interpretarComandoVoz("brinco mil e vinte"))

    @Test fun pesoPorExtensoEDecimal() {
        assertEquals(listOf(ComandoVoz.Peso(350.0)), interpretarComandoVoz("peso trezentos e cinquenta"))
        assertEquals(listOf(ComandoVoz.Peso(350.5)), interpretarComandoVoz("peso 350,5 kg"))
        assertEquals(listOf(ComandoVoz.Peso(350.5)), interpretarComandoVoz("peso 350 vírgula 5"))
    }

    @Test fun idadeEmMesesOuAnos() {
        assertEquals(listOf(ComandoVoz.Idade(18)), interpretarComandoVoz("idade 18 meses"))
        assertEquals(listOf(ComandoVoz.Idade(24)), interpretarComandoVoz("idade 2 anos"))
    }

    @Test fun variosNumaFala() = assertEquals(
        listOf(
            ComandoVoz.Brinco("422"), ComandoVoz.Peso(350.0), ComandoVoz.Sexo(true),
            ComandoVoz.Raca("Nelore"), ComandoVoz.Salvar
        ),
        interpretarComandoVoz("brinco 422 peso 350 macho nelore salvar")
    )

    @Test fun femeaComAcento() = assertEquals(listOf(ComandoVoz.Sexo(false)), interpretarComandoVoz("Fêmea"))

    @Test fun conversaNaoViraComando() = assertEquals(emptyList<ComandoVoz>(), interpretarComandoVoz("passa o boi aí"))
}
