package br.com.alura.gestbov.ui

import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.data.ultimaPesagemDoLote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pesagem que começa num dia e termina no outro conta como uma só. */
class PesagemDeDoisDiasTest {

    private val dia = 24L * 60 * 60 * 1000
    private val fuso = java.util.TimeZone.getTimeZone("GMT-03:00")
    private val hoje = 20_000L * dia + 15 * 3_600_000L // meio-dia em GMT-3

    private fun animal(id: Long) = Animal(
        id = id, fazendaId = "f", brinco = "$id", sexo = "Fêmea", categoria = "vaca", raca = "Nelore",
        lote = "3", pasto = "", criadoEm = 0L
    )

    private fun pesou(id: Long, quando: Long, peso: Int = 300) = Evento(
        fazendaId = "f", tipo = TipoEvento.PESAGEM, brinco = "$id", titulo = "Pesagem registrada",
        detalhe = "$peso kg", dataHora = quando, comHora = true
    )

    private val lote = listOf(animal(1), animal(2))

    @Test
    fun metadeOntemMetadeHojeFicaCompleta() {
        val u = ultimaPesagemDoLote(lote, "3", listOf(pesou(1, hoje - dia), pesou(2, hoje)), fuso)!!
        assertTrue(u.completa)
        assertEquals(setOf("1", "2"), u.brincosPesados)
    }

    @Test
    fun doisDiasAtrasNaoJunta() {
        val u = ultimaPesagemDoLote(lote, "3", listOf(pesou(1, hoje - 2 * dia), pesou(2, hoje)), fuso)!!
        assertEquals(listOf("1"), u.faltam)
    }

    @Test
    fun pesadoNosDoisDiasValeOPesoDeHoje() {
        val u = ultimaPesagemDoLote(listOf(animal(1)), "3", listOf(pesou(1, hoje, 320), pesou(1, hoje - dia, 300)), fuso)!!
        assertEquals(320.0, u.pesoMedio!!, 0.0)
    }
}
