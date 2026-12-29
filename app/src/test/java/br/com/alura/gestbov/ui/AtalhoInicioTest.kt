package br.com.alura.gestbov.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** O cargo manda no que existe: a personalização da tela inicial nunca mostra o que ele não tem. */
class AtalhoInicioTest {

    private fun de(perfil: PerfilTelas) = AtalhoInicio.entries.filter { it.permitido(perfil) }.toSet()

    @Test
    fun gerenteTemTodos() = assertEquals(AtalhoInicio.entries.toSet(), de(PerfilTelas.COMPLETO))

    @Test
    fun peaoNaoTemHistoricoNemPainel() =
        assertEquals(AtalhoInicio.entries.toSet() - AtalhoInicio.HISTORICO - AtalhoInicio.PAINEL, de(PerfilTelas.CAMPO))

    @Test
    fun veterinarioNaoPesaNemCadastraNemMove() = assertEquals(
        setOf(AtalhoInicio.MANEJO, AtalhoInicio.CONFERIR, AtalhoInicio.ANOTAR, AtalhoInicio.HISTORICO),
        de(PerfilTelas.VETERINARIO)
    )
}
