package br.com.alura.gestbov.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComandoTelaTest {
    private val palavras = listOf("bicheira", "urgente", "nao urgente", "Engorda 2", "Recria")
    private fun ouvir(fala: String) = interpretarComandoTela(fala, palavras)

    @Test fun brincoEPeso() {
        assertEquals(listOf(ComandoTela.Brinco("422")), ouvir("brinco quatro dois dois"))
        assertEquals(listOf(ComandoTela.Peso(350.5)), ouvir("peso 350,5 kg"))
        assertEquals(listOf(ComandoTela.Brinco("422"), ComandoTela.PegarPeso), ouvir("brinco 422 pegar o peso"))
    }

    @Test fun centenaColadaNoPeso() {
        assertEquals(listOf(ComandoTela.Peso(350.0)), ouvir("peso 3050"))
        assertEquals(listOf(ComandoTela.Peso(487.0)), ouvir("peso 4087 kg"))
        assertEquals(listOf(ComandoTela.Peso(1050.0)), ouvir("peso 1050"))
        assertTrue(ouvir("peso 3500").single() is ComandoTela.Erro)
        assertEquals(listOf(ComandoTela.Brinco("3050")), ouvir("brinco 3050"))
    }

    @Test fun acoes() {
        assertEquals(listOf(ComandoTela.Desfazer), ouvir("desfazer"))
        assertEquals(listOf(ComandoTela.Finalizar), ouvir("finalizar"))
        assertEquals(listOf(ComandoTela.Finalizar), ouvir("salvar"))
        assertEquals(listOf(ComandoTela.Confirmar), ouvir("sim"))
        assertEquals(listOf(ComandoTela.Cancelar), ouvir("não"))
        assertEquals(listOf(ComandoTela.Cancelar), ouvir("cancela"))
        assertEquals(listOf(ComandoTela.Parar), ouvir("parar de ouvir"))
    }

    @Test fun palavrasDaTela() {
        assertEquals(listOf(ComandoTela.Palavra("nao urgente")), ouvir("não urgente"))
        assertEquals(listOf(ComandoTela.Palavra("Engorda 2")), ouvir("estágio engorda 2"))
        assertEquals(
            listOf(
                ComandoTela.Brinco("422"), ComandoTela.Palavra("bicheira"), ComandoTela.Palavra("urgente"),
                ComandoTela.Observacao("Pata traseira inchada"), ComandoTela.Finalizar
            ),
            ouvir("brinco 422 bicheira urgente observação pata traseira inchada salvar")
        )
    }

    @Test fun conversaNaoViraComando() = assertEquals(emptyList<ComandoTela>(), ouvir("passa o boi aí"))

    @Test fun errosViramAlerta() {
        assertTrue(ouvir("peso 5").single() is ComandoTela.Erro)
        assertTrue(ouvir("brinco").single() is ComandoTela.Erro)
    }
}
