package br.com.alura.gestbov.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

/** Aplicação feita sem internet (Manejo e ficha): sobe uma vez só, mesmo com a rede caindo no meio. */
class FilaAplicacoesTest {

    private class DaoFalso : AplicacaoPendenteDao {
        val itens = mutableListOf<AplicacaoPendente>()
        override suspend fun inserir(aplicacao: AplicacaoPendente): Long {
            val id = (itens.maxOfOrNull { it.id } ?: 0L) + 1
            itens += aplicacao.copy(id = id)
            return id
        }
        override suspend fun listar(fazendaId: String) = itens.filter { it.fazendaId == fazendaId }
        override fun contar(fazendaId: String): Flow<Int> = flowOf(itens.count { it.fazendaId == fazendaId })
        override suspend fun excluir(id: Long) { itens.removeAll { it.id == id } }
        override suspend fun excluirDoAnimal(animalId: Long) { itens.removeAll { it.animalId == animalId } }
        override suspend fun marcarTalvezEnviada(id: Long) {
            val i = itens.indexOfFirst { it.id == id }
            itens[i] = itens[i].copy(talvezEnviada = true)
        }
        override suspend fun apagarDaFazenda(fazendaId: String) { itens.removeAll { it.fazendaId == fazendaId } }
    }

    private val dao = DaoFalso()
    private val naBase = mutableListOf<String>()      // chaves que a base registrou
    private var remotoId: String? = "r1"
    private var aoEnviar: (AplicacaoPendente) -> Unit = { naBase += it.chave }

    private val fila = FilaAplicacoes(
        dao = dao,
        buscarAnimal = {
            Animal(
                id = it, remotoId = remotoId, brinco = "101", fazendaId = "f1",
                raca = "Nelore", sexo = "macho", categoria = "Boi", lote = ""
            )
        },
        enviador = { _, p -> aoEnviar(p) },
        conferidor = { _, chave -> chave in naBase },
        aoRecusar = { _, motivo -> error("não devia recusar: $motivo") }
    )

    private fun aplicacao(chave: String, talvez: Boolean = false) = AplicacaoPendente(
        fazendaId = "f1", animalId = 1, brinco = "101", itemId = "i1", itemNome = "Vermífugo",
        dose = 5.0, dataMillis = 0, observacao = "", chave = chave, talvezEnviada = talvez
    )

    @Test
    fun guardadaSemInternet_sobeUmaVez() = runBlocking {
        dao.inserir(aplicacao("a1"))
        fila.enviar("f1")
        fila.enviar("f1")
        assertEquals(listOf("a1"), naBase)
        assertTrue(dao.itens.isEmpty())
    }

    @Test
    fun caiuNoMeioMasChegou_naoRepete() = runBlocking {
        // a ficha mandou, a base gravou e a resposta se perdeu: entra na fila como "talvez enviada"
        naBase += "a1"
        dao.inserir(aplicacao("a1", talvez = true))
        fila.enviar("f1")
        assertEquals(listOf("a1"), naBase)
        assertTrue(dao.itens.isEmpty())
    }

    @Test
    fun caiuNoMeioENaoChegou_enviaDepois() = runBlocking {
        dao.inserir(aplicacao("a1", talvez = true))
        fila.enviar("f1")
        assertEquals(listOf("a1"), naBase)
        assertTrue(dao.itens.isEmpty())
    }

    @Test
    fun respostaPerdidaNoEnvioDaFila_naoRepete() = runBlocking {
        dao.inserir(aplicacao("a1"))
        aoEnviar = { naBase += it.chave; throw SocketTimeoutException() }
        fila.enviar("f1")
        assertEquals(1, dao.itens.size) // ainda não sabe se chegou
        aoEnviar = { naBase += it.chave }
        fila.enviar("f1")
        assertEquals(listOf("a1"), naBase)
        assertTrue(dao.itens.isEmpty())
    }

    @Test
    fun semRede_ficaNaFila() = runBlocking {
        dao.inserir(aplicacao("a1"))
        aoEnviar = { throw IOException("sem rede") }
        fila.enviar("f1")
        assertEquals(1, dao.itens.size)
        assertTrue(naBase.isEmpty())
    }

    @Test
    fun animalQueAindaNaoSubiu_esperaEDepoisVai() = runBlocking {
        remotoId = null
        dao.inserir(aplicacao("a1"))
        fila.enviar("f1")
        assertEquals(1, dao.itens.size)
        remotoId = "r1"
        fila.enviar("f1")
        assertEquals(listOf("a1"), naBase)
    }
}
