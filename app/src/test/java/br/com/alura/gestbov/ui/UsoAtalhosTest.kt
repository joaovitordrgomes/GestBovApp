package br.com.alura.gestbov.ui

import br.com.alura.gestbov.ui.AtalhoInicio.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

/** Início do peão: 4 atalhos grandes, os que ele mais usa, sem trocar de lugar durante o dia. */
class UsoAtalhosTest {

    private val hoje = 20_000L
    private val doPeao = AtalhoInicio.entries.filter { it.permitido(PerfilTelas.CAMPO) }
    private fun dias(a: AtalhoInicio, vararg atras: Int) = atras.map { "${hoje - it}:${a.name}" }.toSet()

    @Test
    fun semUsoMostraOPadrao() =
        assertEquals(listOf(PESAR, MANEJO, CADASTRAR, MOVER), atalhosPrincipais(doPeao, emptySet(), hoje))

    @Test
    fun oMaisUsadoEntraNaOrdemDeSempre() {
        val uso = dias(ANOTAR, 1, 2, 3) + dias(PESAR, 1) + dias(CADASTRAR, 2) + dias(MANEJO, 1)
        assertEquals(listOf(PESAR, MANEJO, CADASTRAR, ANOTAR), atalhosPrincipais(doPeao, uso, hoje))
    }

    @Test
    fun umDiaSoNaoTiraOPadrao() =
        assertEquals(listOf(PESAR, MANEJO, CADASTRAR, MOVER), atalhosPrincipais(doPeao, dias(CONFERIR, 1), hoje))

    @Test
    fun usoDeHojeSoValeAmanha() {
        val uso = dias(CONFERIR, 0, 1)
        assertEquals(false, CONFERIR in atalhosPrincipais(doPeao, uso, hoje))
        assertEquals(true, CONFERIR in atalhosPrincipais(doPeao, uso, hoje + 1))
    }

    @Test
    fun usoAntigoNaoConta() =
        assertEquals(false, CONFERIR in atalhosPrincipais(doPeao, dias(CONFERIR, 31, 32, 33), hoje))

    @Test
    fun poucosAtalhosAparecemTodos() {
        val cinco = listOf(PESAR, MANEJO, MOVER, ANOTAR, VINCULAR)
        assertEquals(cinco, atalhosPrincipais(cinco, emptySet(), hoje))
    }

    @Test
    fun abrirVariasVezesNoDiaContaUmaELimpaOVelho() {
        val uso = registrarUso(registrarUso(dias(PESAR, 40), MOVER, hoje), MOVER, hoje)
        assertEquals(setOf("$hoje:MOVER"), uso)
    }

    @Test
    fun oDiaViraNaMeiaNoiteDaqui() {
        val sp = TimeZone.getTimeZone("GMT-03:00")
        val meiaNoite = 20_000L * 86_400_000L + 3 * 3_600_000L
        assertEquals(20_000L, diaLocal(meiaNoite, sp))
        assertEquals(19_999L, diaLocal(meiaNoite - 1, sp))
    }
}
