package br.com.alura.gestbov.balanca

import kotlin.math.abs
import kotlin.math.round

/**
 * Camada 3 da balança — estabilidade. O KM-3 manda o peso o tempo todo, e com o
 * animal se mexendo ele oscila. Só vale a leitura que ASSENTOU: todas as amostras
 * dentro da tolerância (máx − mín) durante [duracaoMs].
 *
 * Tolerância (dez/2026, campo): era 0,5 kg fixo. Com as células de carga o KM-3 anda de
 * 0,5 em 0,5 kg (ou de 1 em 1) e um boi vivo nunca fica parado num número só: 348/349/348
 * já passava de 0,5 kg e o peso não travava ("às vezes o app não pega o peso"). Agora é
 * [toleranciaRelativa] do peso, entre [toleranciaMinimaKg] e [toleranciaMaximaKg]
 * (≈ 3,5 kg num animal de 350 kg). O teto segura o equipamento sem célula (6410/6420).
 *
 * Não firmou (dez/2026, campo): o peso NÃO fica bloqueado. Com o animal em cima há
 * [esperaMaximaMs], vale a média do último segundo mesmo balançando. Só espera mais (até
 * [esperaSubindoMs]) se o peso ainda está mudando muito: é o animal subindo na balança, e pegar
 * ali gravaria o boi com meio peso.
 *
 * Quando assenta, devolve o peso UMA vez (média da janela, 1 casa) e fica "travado".
 * Destrava quando o animal sai (peso < [pesoMinimoKg]) ou o peso muda mais que
 * [rearmeKg] (outro animal / ajuste grande). Assim o mesmo boi não é gravado 30 vezes.
 *
 * Kotlin puro: testável no JVM com relógio falso.
 */
class FiltroEstabilidade(
    private val duracaoMs: Long = 1_000,
    private val toleranciaMinimaKg: Double = 1.0,
    private val toleranciaMaximaKg: Double = 4.0,
    private val toleranciaRelativa: Double = 0.01,
    private val minimoAmostras: Int = 3,
    private val pesoMinimoKg: Double = 20.0,
    private val rearmeKg: Double = 15.0,
    private val esperaMaximaMs: Long = 2_000,
    private val esperaSubindoMs: Long = 4_000,
    /** Acima disso é defeito da balança: só trava se firmar (e a tela avisa). */
    private val pesoMaximoKg: Double = 2_000.0,
    private val agora: () -> Long = System::currentTimeMillis
) {
    private class Amostra(val kg: Double, val t: Long)

    /** Quanto o peso pode variar (máx − mín) e ainda contar como parado. */
    fun toleranciaPara(kg: Double): Double =
        (kg * toleranciaRelativa).coerceIn(toleranciaMinimaKg, toleranciaMaximaKg)

    private val janela = ArrayDeque<Amostra>()

    // Máximo e mínimo da janela mantidos aos poucos (deques monotônicos): cada amostra entra e sai
    // uma vez, então medir a faixa (máx − mín) custa O(1) por leitura em vez de varrer a janela.
    // [maiores] fica em ordem decrescente de kg (a frente é o máximo); [menores], crescente.
    private val maiores = ArrayDeque<Amostra>()
    private val menores = ArrayDeque<Amostra>()

    private fun adicionar(a: Amostra) {
        janela.addLast(a)
        while (maiores.isNotEmpty() && maiores.last().kg <= a.kg) maiores.removeLast()
        maiores.addLast(a)
        while (menores.isNotEmpty() && menores.last().kg >= a.kg) menores.removeLast()
        menores.addLast(a)
    }

    private fun removerMaisAntiga() {
        val a = janela.removeFirst()
        if (maiores.firstOrNull() === a) maiores.removeFirst()
        if (menores.firstOrNull() === a) menores.removeFirst()
    }

    private fun limparJanela() {
        janela.clear()
        maiores.clear()
        menores.clear()
    }

    /** Desde quando o animal atual está em cima, e o que a balança mandou no último segundo. */
    private var emCimaDesde: Long? = null
    private val ultimoSegundo = ArrayDeque<Amostra>()

    private fun faixaKg(): Double = maiores.first().kg - menores.first().kg

    /** Peso em que travou, ou null se está medindo/vazia. */
    var pesoTravado: Double? = null
        private set

    val travado: Boolean get() = pesoTravado != null

    /** Devolve o peso estável uma vez por pesagem; null no resto do tempo. */
    fun alimentar(kg: Double): Double? {
        val t = agora()

        pesoTravado?.let { travadoKg ->
            if (kg < pesoMinimoKg || abs(kg - travadoKg) > rearmeKg) {
                limpar()
            } else {
                return null // mesmo animal ainda em cima: não repete
            }
        }

        if (kg < pesoMinimoKg) { // balança vazia/ruído de zero
            limpar()
            return null
        }

        val amostra = Amostra(kg, t)
        val desde = emCimaDesde ?: t.also { emCimaDesde = it }
        ultimoSegundo.addLast(amostra)
        while (t - ultimoSegundo.first().t > duracaoMs) ultimoSegundo.removeFirst()

        adicionar(amostra)
        // tira as amostras mais antigas até o que sobrou caber na tolerância
        val tolerancia = toleranciaPara(kg)
        while (janela.size > 1 && faixaKg() > tolerancia) {
            removerMaisAntiga()
        }

        if (janela.size >= minimoAmostras && janela.last().t - janela.first().t >= duracaoMs) {
            return travar(janela)
        }

        // não firmou: pega assim mesmo, sem prender o manejo
        val emCima = t - desde
        val subindo = ultimoSegundo.maxOf { it.kg } - ultimoSegundo.minOf { it.kg } > rearmeKg
        if (kg <= pesoMaximoKg && ultimoSegundo.size >= minimoAmostras &&
            emCima >= (if (subindo) esperaSubindoMs else esperaMaximaMs)
        ) {
            return travar(ultimoSegundo)
        }
        return null
    }

    private fun travar(amostras: Collection<Amostra>): Double {
        val valor = round(amostras.map { it.kg }.average() * 10) / 10
        limpar()
        pesoTravado = valor
        return valor
    }

    /** Ao reconectar: o que ficou da conexão anterior não vale mais. */
    fun limpar() {
        limparJanela()
        ultimoSegundo.clear()
        emCimaDesde = null
        pesoTravado = null
    }
}