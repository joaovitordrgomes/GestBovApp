package br.com.alura.gestbov.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PastoDoEstagioTest {
    private val v = listOf(
        VinculoPasto("Recria · P1", 2, "P1"), VinculoPasto("Recria · P2", 2, "P2"),
        VinculoPasto("Engorda", 3, "P3"), VinculoPasto("Quarentena", null, null)
    )

    private fun pode(lote: String?, pasto: String?, avulso: Boolean = false) = DestinoNaBase.Pode(lote, pasto, avulso)

    @Test
    fun soPastoVaiParaOLoteIrmao() =
        assertEquals(pode("Recria · P2", "P2"), resolverDestino(v, "Recria · P1", null, " p2 ").let {
            (it as DestinoNaBase.Pode).copy(pasto = it.pasto?.uppercase())
        })

    @Test
    fun soEstagioLevaOPastoDele() = assertEquals(pode("Engorda", "P3"), resolverDestino(v, "Recria · P1", "Engorda", null))

    @Test
    fun estagioEPastoEscolhidosJuntos() {
        assertEquals(pode("Recria · P2", "P2"), resolverDestino(v, "Engorda", "Recria · P1", "P2"))
        assertEquals(pode("Engorda", "P3"), resolverDestino(v, null, "Engorda", "P3"))
    }

    @Test
    fun pastoDeOutroEstagioNaoDa() {
        val r = resolverDestino(v, "Recria · P1", null, "P3")
        assertTrue(r is DestinoNaBase.PastoDeOutroEstagio)
        assertTrue("P3" in (r as DestinoNaBase.PastoDeOutroEstagio).motivo)
    }

    @Test
    fun semPastoNoLoteOPastoVaiSozinho() {
        assertEquals(pode(null, "P3", true), resolverDestino(v, "Quarentena", null, "P3"))
        assertEquals(pode(null, "P3", true), resolverDestino(v, "", null, "P3")) // animal sem lote
        assertEquals(pode("Novo", "P3", true), resolverDestino(v, null, "Novo", "P3")) // lote que a base ainda não tem
        assertEquals(pode(null, "P3", true), resolverDestino(emptyList(), "Engorda", null, "P3")) // lista não carregada
    }

    @Test
    fun jaEstaLa() = assertEquals(pode(null, "P1"), resolverDestino(v, "Recria · P1", null, "P1"))

    @Test
    fun quaisPastosAparecem() {
        assertTrue(pastoServe(v, listOf("Recria · P1"), "P2"))
        assertFalse(pastoServe(v, listOf("Recria · P1", "Engorda"), "P2"))
        assertTrue(pastoServe(emptyList(), listOf("X"), "P2"))
    }
}
