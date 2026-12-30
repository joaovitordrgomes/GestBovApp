package br.com.alura.gestbov.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PesoDeSaidaTest {
    @Test
    fun aceitaBoiMuitoPesado() = assertEquals("1350", pesoSaidaDigitado("1350"))

    @Test
    fun ficaSoComOsNumeros() {
        assertEquals("620", pesoSaidaDigitado("620 kg"))
        assertEquals("80", pesoSaidaDigitado("080"))
        assertEquals("", pesoSaidaDigitado("-"))
        assertEquals("", pesoSaidaDigitado("0"))
    }
}
