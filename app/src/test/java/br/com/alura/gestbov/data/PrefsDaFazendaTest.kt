package br.com.alura.gestbov.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PrefsDaFazendaTest {
    @Test
    fun cadaFazendaTemOSeuArquivo() {
        val a = PrefsDaFazenda.nomeDoArquivo(PrefsDaFazenda.CADASTRO, "aaa-1")
        assertNotEquals(a, PrefsDaFazenda.nomeDoArquivo(PrefsDaFazenda.CADASTRO, "bbb-2"))
        assertNotEquals(a, PrefsDaFazenda.nomeDoArquivo(PrefsDaFazenda.CADASTRO, null))
        assertNotEquals(PrefsDaFazenda.CADASTRO, a) // o arquivo antigo, de todas as fazendas
    }

    @Test
    fun rascunhoDaPesagemSeparado() {
        assertNotEquals(idSessaoPesagem("aaa-1"), idSessaoPesagem("bbb-2"))
        assertNotEquals(SESSAO_PESAGEM_ANTIGA, idSessaoPesagem(null))
    }

    @Test
    fun estagioDeOutraFazendaNaoVem() {
        assertEquals("", lembradoNaFazenda("WPT", listOf("Cria", "Engorda")))
        assertEquals("", lembradoNaFazenda("WPT", emptyList()))
        assertEquals("", lembradoNaFazenda(null, listOf("WPT")))
        assertEquals("Engorda", lembradoNaFazenda(" engorda ", listOf("Cria", "Engorda")))
    }
}
