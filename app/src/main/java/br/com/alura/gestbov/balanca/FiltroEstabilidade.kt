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

    private fun faixaKg(): Double = maiores.first().kg - menores.first().kg

    /** Peso em que travou, ou null se está medindo/vazia. */
    var pesoTravado: Double? = null
        private set

    val travado: Boolean get() = pesoTravado != null

    /**
     * Para o visor: a leitura ATUAL [kg] está parada no peso em que travou?
     * (`travado` fica true até o peso mudar [rearmeKg]; isso enganava a tela
     * mostrando "estável" enquanto o peso ainda subia alguns kg.)
     */
    fun estavelPara(kg: Double): Boolean =
        pesoTravado?.let { abs(kg - it) <= toleranciaPara(it) } == true

    /** Devolve o peso estável uma vez por pesagem; null no resto do tempo. */
    fun alimentar(kg: Double): Double? {
        val t = agora()

        pesoTravado?.let { travadoKg ->
            if (kg < pesoMinimoKg || abs(kg - travadoKg) > rearmeKg) {
                pesoTravado = null
                limparJanela()
            } else {
                return null // mesmo animal ainda em cima: não repete
            }
        }

        if (kg < pesoMinimoKg) { // balança vazia/ruído de zero
            limparJanela()
            return null
        }

        adicionar(Amostra(kg, t))
        // tira as amostras mais antigas até o que sobrou caber na tolerância
        val tolerancia = toleranciaPara(kg)
        while (janela.size > 1 && faixaKg() > tolerancia) {
            removerMaisAntiga()
        }

        if (janela.size >= minimoAmostras && janela.last().t - janela.first().t >= duracaoMs) {
            val valor = round(janela.map { it.kg }.average() * 10) / 10
            pesoTravado = valor
            limparJanela()
            return valor
        }
        return null
    }

    /** Ao reconectar: o que ficou da conexão anterior não vale mais. */
    fun limpar() {
        limparJanela()
        pesoTravado = null
    }
}