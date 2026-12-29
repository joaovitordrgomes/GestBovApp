package br.com.alura.gestbov.ui

import br.com.alura.gestbov.api.AnimalContasDto
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.TipoEvento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ContasLoteTest {

    private val hoje = LocalDate.of(2026, 12, 29)

    private fun boi(
        brinco: String, status: String = "ativo", compra: Double? = 3000.0, direto: Double? = compra,
        chegou: Double? = 300.0, agora: Double? = 450.0, venda: Double? = null, incompleto: Boolean = false,
        compraId: String? = "c1", loteId: String? = "l1", pesado: Boolean = true, gmd: Double? = null
    ) = AnimalContasDto(
        id = brinco, brinco = brinco, status = status, compraId = compraId, loteId = loteId, loteNome = "Engorda",
        dataEntrada = "2026-09-20", dataSaida = if (status == "ativo") null else "2026-12-19",
        pesoEntrada = chegou, pesoAtual = agora, primeiroPeso = if (pesado) agora else null,
        gmdTotal = gmd, custoTotal = compra, custoDireto = direto, custoIncompleto = incompleto, valorVenda = venda
    )

    private fun conta(vararg a: AnimalContasDto, preco: Double? = 300.0) =
        calcularContas(a.toList(), preco, 30.0, hoje)

    @Test
    fun lucroDoLoteComVendidoEAtivo() {
        // ativo: 450/30 = 15 @ x 300 = 4500; custou 3000 + 50 de remédio. Vendido: 5000 - 3100
        val c = conta(boi("1", direto = 3050.0), boi("2", "vendido", direto = 3100.0, venda = 5000.0))
        assertEquals(6000.0, c.compra, 0.001)
        assertEquals(150.0, c.remedio, 0.001)
        assertEquals(5000.0, c.recebido, 0.001)
        assertEquals(4500.0, c.valorHoje!!, 0.001)
        assertEquals(3350.0, c.resultado!!, 0.001)
        assertEquals(3050.0 / 15, c.arrobaDeEmpate!!, 0.001)
        assertEquals(95, c.diasMedio)
    }

    @Test
    fun animalSemValorDeCompraNaoViraLucro() {
        val c = conta(boi("1"), boi("2", compra = null, direto = 40.0))
        assertEquals(1500.0, c.resultado!!, 0.001)
        assertEquals(1, c.semCusto)
        assertEquals(1, c.naConta)
        assertEquals(0.0, c.remedio, 0.001)
    }

    @Test
    fun mortoPesaNaContaETransferidoNao() {
        val c = conta(boi("1"), boi("2", "morto"), boi("3", "transferido"))
        assertEquals(-1500.0, c.resultado!!, 0.001)
        assertEquals(1, c.perdidos)
        assertEquals(2, c.naConta)
    }

    @Test
    fun vendidoSemValorFicaDeFora() {
        val c = conta(boi("1"), boi("2", "vendido", venda = null))
        assertEquals(1, c.semValor)
        assertEquals(1500.0, c.resultado!!, 0.001)
    }

    @Test
    fun semPrecoDaArrobaMostraCustoSemResultado() {
        val c = conta(boi("1"), preco = null)
        assertNull(c.resultado)
        assertEquals(3000.0, c.custo, 0.001)
        assertEquals(200.0, c.arrobaDeEmpate!!, 0.001)
    }

    @Test
    fun todosVendidosNaoPrecisamDoPrecoDaArroba() {
        assertEquals(1000.0, conta(boi("1", "vendido", venda = 4000.0), preco = null).resultado!!, 0.001)
    }

    @Test
    fun vendidoSemValorFicaDeForaMesmoSemPrecoDaArroba() {
        val c = conta(boi("1", "vendido", venda = 4000.0), boi("2", "vendido"), preco = null)
        assertEquals(1000.0, c.resultado!!, 0.001)
        assertEquals(1, c.semValor)
    }

    @Test
    fun ganhoSoContaQuemFoiPesadoDepois() {
        val c = conta(boi("1", gmd = 1.5), boi("2", agora = 300.0, pesado = false))
        assertEquals(1, c.comGanho)
        assertEquals(150.0, c.ganhoMedio!!, 0.001)
        assertEquals(1.5, c.gmd!!, 0.001)
    }

    @Test
    fun loteVazioNaoQuebra() {
        val c = conta()
        assertNull(c.resultado)
        assertNull(c.arrobaDeEmpate)
        assertNull(c.gmd)
    }

    @Test
    fun agrupaPorCompraComSemCompraNoFim() {
        val compras = listOf(
            CompraResumo("c1", 111111, "2026-09-01", "Boa Vista", "kg", null, 1),
            CompraResumo("c2", 222222, "2026-11-01", null, "kg", null, 1)
        )
        val g = agruparLotes(
            listOf(boi("1"), boi("2", compraId = null), boi("3", compraId = "c2")),
            AgruparLote.COMPRA, compras, 300.0, 30.0, hoje
        )
        assertEquals(listOf("CP-222222", "CP-111111", "Sem compra"), g.map { it.titulo })
        assertEquals("01/09 · Boa Vista", g[1].apoio)
        val e = agruparLotes(listOf(boi("1"), boi("2", loteId = null)), AgruparLote.ESTAGIO, compras, 300.0, 30.0, hoje)
        assertEquals(listOf("Estágio Engorda", "Sem estágio"), e.map { it.titulo })
    }

    private fun pesagem(brinco: String, dia: String, kg: Int) = Evento(
        fazendaId = "f", tipo = TipoEvento.PESAGEM, brinco = brinco, titulo = "Pesagem", detalhe = "$kg kg",
        dataHora = LocalDate.parse(dia).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )

    @Test
    fun curvaLigaChegadaAteAUltimaPesagem() {
        val eventos = mapOf("1" to listOf(pesagem("1", "2026-09-30", 320), pesagem("1", "2026-01-01", 900)))
        val c = curvaDePeso(listOf(boi("1")), eventos, 3, ZoneOffset.UTC)
        assertEquals(listOf(300.0, 310.0, 320.0), c.map { it.kg })
        assertTrue(curvaDePeso(listOf(boi("1")), emptyMap(), 3, ZoneOffset.UTC).isEmpty())
    }
}
