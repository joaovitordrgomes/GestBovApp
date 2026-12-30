package br.com.alura.gestbov.ui

import br.com.alura.gestbov.api.ItemSanitario
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

/** O estoque tem de aparecer na hora, com ou sem internet. */
class EstoqueDoCelularTest {
    private fun item(saldo: Double, id: String = "a") = ItemSanitario(id, "Ivomec", "medicamento", "ml", 10, saldo)

    private val disco = mutableMapOf<String, List<ItemSanitario>>()
    private var fazenda: String? = "f1"
    private var online = true
    private var relogio = 1_000_000_000L
    private var buscas = 0
    private var rede: suspend () -> List<ItemSanitario> = { listOf(item(100.0)) }
    private val vistos = mutableListOf<Double?>()
    private val falhas = mutableListOf<Throwable>()

    private fun novo() = EstoqueDoCelular(
        CoroutineScope(Dispatchers.Unconfined), { fazenda }, { online }, { buscas++; rede() },
        { disco[it].orEmpty() }, { f, l -> disco[f] = l }, { relogio }
    )

    private fun EstoqueDoCelular.abrir() =
        carregar { r -> r.onSuccess { vistos += it.firstOrNull()?.saldoAplicacao }.onFailure { falhas += it } }

    @Test
    fun semInternetMostraOGuardadoSemEsperarARede() {
        disco["f1"] = listOf(item(50.0))
        online = false
        val e = novo()
        e.abrir()
        assertEquals(listOf<Double?>(50.0), vistos)
        assertEquals(0, buscas)
        assertTrue(e.desatualizado.value)
        assertEquals("Ivomec", e["a"]?.nome)
    }

    @Test
    fun sinalFracoMostraOGuardadoEDepoisTroca() {
        disco["f1"] = listOf(item(50.0))
        val resposta = CompletableDeferred<List<ItemSanitario>>()
        rede = { resposta.await() }
        novo().abrir()
        assertEquals(listOf<Double?>(50.0), vistos) // a rede ainda não respondeu
        resposta.complete(listOf(item(40.0)))
        assertEquals(listOf<Double?>(50.0, 40.0), vistos)
        assertEquals(40.0, disco["f1"]!!.single().saldoAplicacao!!, 0.0)
    }

    @Test
    fun redeQueCaiNoMeioNaoViraErro() {
        disco["f1"] = listOf(item(50.0))
        rede = { throw IOException() }
        val e = novo()
        e.abrir()
        assertTrue(falhas.isEmpty())
        assertTrue(e.desatualizado.value)
    }

    @Test
    fun nuncaBaixouESemInternetAvisa() {
        rede = { throw IOException() }
        online = false
        novo().abrir()
        assertEquals(1, falhas.size)
    }

    @Test
    fun buscouHaPoucoNaoBuscaDeNovo() {
        val e = novo()
        e.abrir(); e.abrir()
        assertEquals(1, buscas)
        relogio += 6 * 60_000
        e.abrir()
        assertEquals(2, buscas)
    }

    @Test
    fun aplicarNaoVoltaAMostrarCarregando() {
        val e = novo()
        e.abrir()
        e.descontar("a", 5.0); e.mudou()
        vistos.clear()
        val resposta = CompletableDeferred<List<ItemSanitario>>()
        rede = { resposta.await() }
        e.abrir()
        assertEquals(listOf<Double?>(95.0), vistos)
    }

    @Test
    fun aplicouDuranteABuscaPegaOSaldoCerto() {
        val primeira = CompletableDeferred<List<ItemSanitario>>()
        rede = { if (buscas == 1) primeira.await() else listOf(item(95.0)) }
        val e = novo()
        e.abrir()
        e.mudou()
        primeira.complete(listOf(item(100.0))) // saldo de antes da aplicação
        assertEquals(listOf<Double?>(95.0), vistos)
    }

    @Test
    fun duasTelasUmaBuscaSo() {
        val resposta = CompletableDeferred<List<ItemSanitario>>()
        rede = { resposta.await() }
        val e = novo()
        e.abrir(); e.abrir()
        resposta.complete(listOf(item(7.0)))
        assertEquals(1, buscas)
        assertEquals(listOf<Double?>(7.0, 7.0), vistos)
    }

    @Test
    fun trocouDeContaNaoMisturaEstoque() {
        disco["f1"] = listOf(item(50.0))
        val resposta = CompletableDeferred<List<ItemSanitario>>()
        rede = { resposta.await() }
        val e = novo()
        e.abrir()
        e.limpar()
        fazenda = "f2"
        resposta.complete(listOf(item(1.0)))
        assertNull(disco["f2"])
        assertNull(e["a"])
    }
}
