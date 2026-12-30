package br.com.alura.gestbov.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class MorteTest {
    private class Dao(val linhas: MutableList<MortePendente>) : MortePendenteDao {
        override suspend fun listar(fazendaId: String) = linhas.filter { it.fazendaId == fazendaId }
        override fun contar(fazendaId: String): Flow<Int> = flowOf(linhas.size)
        override suspend fun inserir(m: MortePendente): Long = 1L.also { linhas += m }
        override suspend fun excluirDoAnimal(animalId: Long): Int {
            val antes = linhas.size
            linhas.removeAll { it.animalId == animalId }
            return antes - linhas.size
        }

        override suspend fun apagarDaFazenda(fazendaId: String) = linhas.clear()
    }

    private val feitas = mutableListOf<String>()
    private val recusadas = mutableListOf<String>()

    private fun morte(id: Long) = MortePendente(
        fazendaId = "f", animalId = id, remotoId = "r$id", brinco = "$id", data = "2026-12-30", causa = null, chave = "c$id"
    )

    private fun animal(id: Long) =
        Animal(id = id, fazendaId = "f", brinco = "$id", raca = "", sexo = "F", categoria = "", lote = "", remotoId = "r$id")

    private fun erro(codigo: Int, corpo: String = "{}") =
        HttpException(Response.error<Any>(codigo, corpo.toResponseBody("application/json".toMediaType())))

    private fun rodar(dao: Dao, comPendencia: Set<Long> = emptySet(), envio: (MortePendente) -> Unit) = runBlocking {
        FilaMortes(
            dao, { animal(it) }, { it in comPendencia }, { envio(it) },
            { feitas += it.brinco; dao.excluirDoAnimal(it.animalId) }, { m, _ -> recusadas += m.brinco }
        ).enviar("f")
    }

    @Test
    fun enviaMasEsperaOQueAindaFaltaSubirDoAnimal() {
        val dao = Dao(mutableListOf(morte(1), morte(2)))
        rodar(dao, comPendencia = setOf(1)) {}
        assertEquals(listOf("2"), feitas)
        assertEquals(listOf(1L), dao.linhas.map { it.animalId })
    }

    @Test
    fun semInternetFicaTudoNaFila() {
        val dao = Dao(mutableListOf(morte(1), morte(2)))
        rodar(dao) { throw IOException() }
        assertEquals(2, dao.linhas.size)
        assertEquals(0, feitas.size + recusadas.size)
    }

    @Test
    fun reenvioDepoisDePerderARespostaContaComoFeito() {
        val dao = Dao(mutableListOf(morte(1)))
        rodar(dao) { throw erro(409, """{"detail":"O animal já está inativo.","code":"animal_inativo"}""") }
        assertEquals(listOf("1"), feitas)
    }

    @Test
    fun recusaSaiDaFilaENaoTravaAsOutras() {
        val dao = Dao(mutableListOf(morte(1), morte(2)))
        rodar(dao) { if (it.animalId == 1L) throw erro(422) }
        assertEquals(listOf("1"), recusadas)
        assertEquals(listOf("2"), feitas)
        assertEquals(0, dao.linhas.size)
    }

    @Test
    fun loginVencidoEspera() {
        val dao = Dao(mutableListOf(morte(1)))
        rodar(dao) { throw erro(401) }
        assertEquals(1, dao.linhas.size)
    }

    @Test
    fun dataDaMorte() {
        assertNull(erroNaDataDaMorte("2026-12-30", "2026-12-30", "2026-12-30"))
        assertNotNull(erroNaDataDaMorte("2026-12-31", "2026-12-30", null))
        assertNotNull(erroNaDataDaMorte(null, "2026-12-30", null))
        assertEquals(
            "Ele foi pesado ou tratado em 29/12/2026. A morte não pode ser antes disso.",
            erroNaDataDaMorte("2026-12-28", "2026-12-30", "2026-12-29")
        )
    }
}
