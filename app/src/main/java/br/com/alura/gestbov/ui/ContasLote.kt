package br.com.alura.gestbov.ui

import br.com.alura.gestbov.api.AnimalContasDto
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.rotuloEstagio
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/*
 * Contas do lote: quanto custou, quanto engordou e quanto deu. Kotlin puro (sem tela), para ser
 * fácil de conferir. O custo de cada animal já vem pronto da base; aqui só se soma por lote.
 */

const val KG_ARROBA_PADRAO = 30.0

enum class AgruparLote(val rotulo: String) { COMPRA("Por compra"), ESTAGIO("Por estágio") }

/** Um lote do painel. [chave] identifica o grupo e serve para reabrir a tela. */
data class GrupoLote(
    val chave: String,
    val titulo: String,
    val apoio: String?,
    val animais: List<AnimalContasDto>,
    val contas: ContasLote
)

/**
 * A conta de um conjunto de animais. Só entram nela os animais com valor de compra e com valor de
 * hoje (ou de venda): somar o gado sem o custo dele inventaria lucro. Quem ficou de fora é contado
 * em [semCusto] e [semValor], para a tela avisar.
 */
data class ContasLote(
    val total: Int,
    val ativos: Int,
    val vendidos: Int,
    /** Mortos e descartados. */
    val perdidos: Int,
    /** Quantos animais entraram na conta de dinheiro. */
    val naConta: Int,
    val compra: Double,
    val remedio: Double,
    /** Recebido pelos vendidos (líquido). */
    val recebido: Double,
    /** Quanto valem hoje os que estão no pasto. null = sem preço da @. */
    val valorHoje: Double?,
    val semCusto: Int,
    val semValor: Int,
    /** Com remédio aplicado de item que nunca teve preço no estoque. */
    val remedioSemPreco: Int,
    /** Preço da @ que só paga o custo dos que estão no pasto. */
    val arrobaDeEmpate: Double?,
    val pesoChegada: Double?,
    val pesoHoje: Double?,
    /** Quantos animais têm os dois pesos (chegada e pesagem depois). */
    val comGanho: Int,
    val ganhoMedio: Double?,
    val ganhoTotal: Double?,
    val gmd: Double?,
    val diasMedio: Int?
) {
    val custo: Double get() = compra + remedio

    /** Lucro (ou prejuízo). null = sem preço da @ ou ninguém entrou na conta. */
    val resultado: Double?
        get() = if (valorHoje == null || naConta == 0) null else recebido + valorHoje - custo

    /** Resultado sobre o custo, em %. */
    val margem: Double? get() = resultado?.takeIf { custo > 0 }?.let { it / custo * 100 }
}

private fun AnimalContasDto.situacao() = status?.trim()?.lowercase() ?: "ativo"
internal fun AnimalContasDto.ativo() = situacao() == "ativo"
private fun AnimalContasDto.vendido() = situacao() == "vendido"

/** Foi para outra fazenda: não é venda nem perda, fica fora do dinheiro. */
private fun AnimalContasDto.transferido() = situacao() == "transferido"

internal fun AnimalContasDto.pesoDeChegada(): Double? =
    (pesoEntrada ?: pesoCompra)?.takeIf { it > 0 }

/** kg ganhos desde a chegada. null = nunca foi pesado depois de chegar. */
internal fun AnimalContasDto.ganho(): Double? {
    if (primeiroPeso == null) return null
    val chegou = pesoDeChegada() ?: return null
    return pesoAtual?.minus(chegou)
}

private fun String?.dia(): LocalDate? =
    this?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/** Dias na fazenda: até a saída ou até hoje. */
internal fun AnimalContasDto.dias(hoje: LocalDate): Int? {
    val de = dataEntrada.dia() ?: return null
    val ate = if (ativo()) hoje else dataSaida.dia() ?: return null
    return ChronoUnit.DAYS.between(de, ate).toInt().takeIf { it >= 0 }
}

private fun List<Double>.media(): Double? = if (isEmpty()) null else average()

fun calcularContas(
    animais: List<AnimalContasDto>,
    precoArroba: Double?,
    kgArroba: Double = KG_ARROBA_PADRAO,
    hoje: LocalDate = LocalDate.now()
): ContasLote {
    fun arrobas(a: AnimalContasDto) = (a.pesoAtual ?: a.pesoDeChegada())?.div(kgArroba)

    fun valor(a: AnimalContasDto): Double? = when {
        a.ativo() -> arrobas(a)?.let { it * (precoArroba ?: return null) }
        a.vendido() -> a.valorVenda
        else -> a.valorVenda ?: 0.0 // morto ou descartado: custou e não voltou
    }

    val donos = animais.filterNot { it.transferido() }
    val comCusto = donos.filter { it.custoTotal != null }
    // sem preço da @ não há resultado; aí a tela ainda mostra o custo de todos
    val base = comCusto.filter { (precoArroba == null && it.ativo()) || valor(it) != null }
    val noPasto = base.filter { it.ativo() }
    val arrobasNoPasto = noPasto.sumOf { arrobas(it) ?: 0.0 }
    val custoNoPasto = noPasto.filter { arrobas(it) != null }.sumOf { it.custoDireto ?: it.custoTotal!! }
    val ganhos = animais.filter { it.ganho() != null }
    return ContasLote(
        total = animais.size,
        ativos = animais.count { it.ativo() },
        vendidos = animais.count { it.vendido() },
        perdidos = animais.count { it.situacao() == "morto" || it.situacao() == "descartado" },
        naConta = base.size,
        compra = base.sumOf { it.custoTotal!! },
        remedio = base.sumOf { ((it.custoDireto ?: it.custoTotal!!) - it.custoTotal!!).coerceAtLeast(0.0) },
        recebido = base.filterNot { it.ativo() }.sumOf { valor(it) ?: 0.0 },
        valorHoje = if (precoArroba == null && donos.any { it.ativo() }) null
        else noPasto.sumOf { valor(it) ?: 0.0 },
        semCusto = donos.size - comCusto.size,
        semValor = comCusto.size - base.size,
        remedioSemPreco = base.count { it.custoIncompleto == true },
        arrobaDeEmpate = if (arrobasNoPasto > 0) custoNoPasto / arrobasNoPasto else null,
        pesoChegada = ganhos.mapNotNull { it.pesoDeChegada() }.media()
            ?: animais.mapNotNull { it.pesoDeChegada() }.media(),
        pesoHoje = ganhos.mapNotNull { it.pesoAtual }.media(),
        comGanho = ganhos.size,
        ganhoMedio = ganhos.mapNotNull { it.ganho() }.media(),
        ganhoTotal = ganhos.takeIf { it.isNotEmpty() }?.sumOf { it.ganho()!! },
        gmd = animais.mapNotNull { it.gmdTotal }.media(),
        diasMedio = animais.mapNotNull { it.dias(hoje)?.toDouble() }.media()?.toInt()
    )
}

/** Junta os animais por compra (mais nova primeiro) ou por estágio (nome). "Sem" fica no fim. */
fun agruparLotes(
    animais: List<AnimalContasDto>,
    por: AgruparLote,
    compras: List<CompraResumo>,
    precoArroba: Double?,
    kgArroba: Double = KG_ARROBA_PADRAO,
    hoje: LocalDate = LocalDate.now()
): List<GrupoLote> {
    fun grupo(chave: String, titulo: String, apoio: String?, lista: List<AnimalContasDto>) =
        GrupoLote(chave, titulo, apoio, lista, calcularContas(lista, precoArroba, kgArroba, hoje))

    return when (por) {
        AgruparLote.COMPRA -> {
            val porId = compras.associateBy { it.id }
            val (sem, com) = animais.partition { it.compraId == null }
            com.groupBy { it.compraId!! }.entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, List<AnimalContasDto>>> { (id, lista) ->
                        porId[id]?.data ?: lista.mapNotNull { it.dataEntrada }.minOrNull().orEmpty()
                    }.thenBy { it.key }
                )
                .map { (id, lista) ->
                    val c = porId[id]
                    grupo(
                        "compra:$id", c?.rotulo ?: "Compra",
                        listOfNotNull(c?.dataCurta, c?.fornecedor).joinToString(" · ").ifEmpty { null },
                        lista
                    )
                } + if (sem.isEmpty()) emptyList()
            else listOf(grupo("compra:", "Sem compra", "Nascidos ou cadastrados sem a compra", sem))
        }

        AgruparLote.ESTAGIO -> {
            val (sem, com) = animais.partition { it.loteId == null }
            com.groupBy { it.loteId!! }
                .map { (id, lista) ->
                    val nome = lista.firstNotNullOfOrNull { it.loteNome?.trim()?.takeIf(String::isNotEmpty) }
                    grupo("estagio:$id", nome?.let { rotuloEstagio(it) } ?: "Estágio apagado", null, lista)
                }
                .sortedBy { it.titulo.lowercase() } +
                    if (sem.isEmpty()) emptyList()
                    else listOf(grupo("estagio:", "Sem estágio", null, sem))
        }
    }
}

// ------------------------------------------------------------------- curva de peso

data class PontoCurva(val dia: LocalDate, val kg: Double)

/**
 * Peso médio do lote ao longo do tempo. Cada animal é pesado num dia diferente: entre duas
 * pesagens dele o peso é ligado por uma reta, e a média de cada dia só usa quem tem peso antes e
 * depois. Dia com menos da metade dos animais fica de fora, senão a curva pularia só porque
 * mudou quem está na conta.
 */
fun curvaDePeso(
    animais: List<AnimalContasDto>,
    eventosPorBrinco: Map<String, List<Evento>>,
    pontos: Int = 10,
    zona: ZoneId = ZoneId.systemDefault()
): List<PontoCurva> {
    val series = animais.mapNotNull { a ->
        val entrada = a.dataEntrada.dia()
        val inicio = entrada?.atStartOfDay(zona)?.toInstant()?.toEpochMilli()
        val fim = a.dataSaida.dia()?.plusDays(1)?.atStartOfDay(zona)?.toInstant()?.toEpochMilli()
        // o brinco pode ter sido de outro animal antes: só o que é do tempo deste
        val meus = eventosPorBrinco[a.brinco?.trim()?.lowercase()].orEmpty()
            .filter { (inicio == null || it.dataHora >= inicio) && (fim == null || it.dataHora < fim) }
        pontosDePeso(meus, inicio, a.pesoDeChegada()).takeIf { it.size >= 2 }
    }
    if (series.isEmpty() || pontos < 2) return emptyList()
    val de = series.minOf { it.first().em }
    val ate = series.maxOf { it.last().em }
    if (ate <= de) return emptyList()
    val minimo = (series.size + 1) / 2
    return (0 until pontos).mapNotNull { i ->
        val t = de + (ate - de) * i / (pontos - 1)
        val pesos = series.mapNotNull { pesoEm(it, t) }
        if (pesos.size < minimo) null
        else PontoCurva(java.time.Instant.ofEpochMilli(t).atZone(zona).toLocalDate(), pesos.average())
    }.distinctBy { it.dia }
}

private fun pesoEm(serie: List<PontoPeso>, t: Long): Double? {
    if (t < serie.first().em || t > serie.last().em) return null
    val depois = serie.indexOfFirst { it.em >= t }
    val b = serie[depois]
    if (b.em == t || depois == 0) return b.kg
    val a = serie[depois - 1]
    return a.kg + (b.kg - a.kg) * (t - a.em) / (b.em - a.em)
}
