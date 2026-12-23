package br.com.alura.gestbov.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ProximoBrincoTest {
    @Test fun maiorMaisUm() = assertEquals("125", proximoBrinco(listOf("12", "124", "99")))
    @Test fun ignoraComLetra() = assertEquals("11", proximoBrinco(listOf("A900", "10", "B12")))
    @Test fun mantemZerosAEsquerda() = assertEquals("0098", proximoBrinco(listOf("0097", "12")))
    @Test fun semNumericoSugereUm() = assertEquals("1", proximoBrinco(listOf("A1", " ")))
    @Test fun vazio() = assertEquals("1", proximoBrinco(emptyList()))
    @Test fun ignoraEspacos() = assertEquals("51", proximoBrinco(listOf(" 50 ")))
}
