package br.com.alura.gestbov

import br.com.alura.gestbov.api.carenciaDoAnimal
import br.com.alura.gestbov.api.comoItem
import br.com.alura.gestbov.api.protocoloDoItem
import br.com.alura.gestbov.api.paraProtocolosParaAplicar
import br.com.alura.gestbov.data.Sexo
import com.google.gson.Gson
import com.google.gson.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Respostas no formato de docs/protocolos.md do backend (30/12/2026). */
class ProtocoloNoManejoTest {
    private fun json(s: String): JsonElement = Gson().fromJson(s, JsonElement::class.java)
    private val item = """{"item_id":"i1","item_nome":"B19","unidade_aplicacao":"ml","dose":2.0,"ordem":1,"saldo":100.0}"""

    private val lista = json(
        """[
        {"id":"p2","nome":"Entrada","ativo":true,"itens":[$item],"etapas":[{"id":"e0","nome":"Etapa 1","ordem":1,"gatilho":"manual","filtro_sexo":null,"itens":[$item]}]},
        {"id":"p1","nome":"Brucelose","ativo":true,"itens":[$item],"etapas":[
          {"id":"e2","nome":"Reforço","ordem":2,"gatilho":"apos_etapa","filtro_sexo":null,"itens":[$item]},
          {"id":"e1","nome":"Dose","ordem":1,"gatilho":"idade","idade_min_meses":3,"idade_max_meses":8,"filtro_sexo":"femea","itens":[$item]}]},
        {"id":"p3","nome":"Desligado","ativo":false,"itens":[$item]},
        {"id":"p4","nome":"Antigo","itens":[$item]}]"""
    ).paraProtocolosParaAplicar()

    @Test
    fun lePrimeiraEtapaERegra() {
        assertEquals(listOf("Antigo", "Brucelose", "Entrada"), lista.map { it.nome })
        val b = lista[1]
        assertEquals("Dose", b.etapa)
        assertEquals(2, b.totalEtapas)
        assertEquals("Só fêmea, de 3 a 8 meses", b.regra)
        assertEquals(100.0, b.saldos["i1"]!!, 0.0)
        assertNull(lista[2].regra)
    }

    @Test
    fun sexoEIdadeComoNaBase() {
        val b = lista[1]
        val dia = LocalDate.of(2026, 12, 30)
        fun f(nasc: LocalDate?) = b.recusa(Sexo.FEMEA, nasc, dia)
        assertEquals("só pode em fêmea", b.recusa(Sexo.MACHO, LocalDate.of(2026, 7, 1), dia))
        assertEquals("sem data de nascimento", f(null))
        assertNull(f(LocalDate.of(2026, 9, 30))) // completa 3 meses hoje
        assertEquals("ainda não tem 3 meses", f(LocalDate.of(2026, 10, 1)))
        assertNull(f(LocalDate.of(2026, 4, 30))) // completa 8 meses hoje: ainda vale
        assertEquals("passou de 8 meses", f(LocalDate.of(2026, 4, 29)))
        assertNull(lista[2].recusa(Sexo.MACHO, null, dia)) // sem regra: todos
    }

    @Test
    fun entraNoLugarDoProduto() {
        val i = lista[1].comoItem()
        assertEquals("Protocolo Brucelose", i.nome)
        assertEquals("p1", protocoloDoItem(i.id))
        assertNull(protocoloDoItem("9b1c-item-do-estoque"))
        assertNull(protocoloDoItem(null))
        assertEquals("B19 2 ml", lista[1].produtos)
    }

    @Test
    fun carenciaVemNoAnimal() {
        assertEquals("2027-02-01", json("""{"animal":{"id":"a","carencia_ate":"2027-02-01"},"aplicacoes":[]}""").carenciaDoAnimal())
        assertNull(json("""{"animal":{"id":"a","carencia_ate":null},"aplicacoes":[]}""").carenciaDoAnimal())
    }
}
