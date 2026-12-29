package br.com.alura.gestbov.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary

/** Um ponto do gráfico. [valor] null = sem dado: a linha pula, não desce a zero. */
data class PontoGrafico(val rotulo: String, val valor: Double?)

/** Linha com o primeiro e o último valor escritos: dá para ler sem eixo. */
@Composable
fun GraficoLinha(
    pontos: List<PontoGrafico>,
    formatar: (Double) -> String,
    descricao: String,
    modifier: Modifier = Modifier
) {
    val com = pontos.filter { it.valor != null }
    if (com.size < 2) return
    val menor = com.minOf { it.valor!! }
    val maior = com.maxOf { it.valor!! }
    // série reta fica no meio, e não colada na borda
    val folga = ((maior - menor) * 0.15).coerceAtLeast(maxOf(kotlin.math.abs(maior), 1.0) * 0.02)
    val base = menor - folga
    val altura = maior + folga - base
    val cor = AccentIcon
    val grade = Border
    Column(
        modifier.fillMaxWidth().semantics {
            contentDescription = "$descricao: " + com.joinToString { "${it.rotulo} ${formatar(it.valor!!)}" }
        },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Pontas(formatar(com.first().valor!!), formatar(com.last().valor!!), forte = true)
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val margem = 6.dp.toPx()
            for (i in 0..2) {
                val y = size.height * i / 2
                drawLine(grade, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            fun em(i: Int, v: Double) = Offset(
                margem + (size.width - 2 * margem) * i / (pontos.size - 1),
                (size.height * (1 - (v - base) / altura)).toFloat()
            )
            var anterior: Offset? = null
            pontos.forEachIndexed { i, p ->
                val v = p.valor ?: return@forEachIndexed
                val aqui = em(i, v)
                anterior?.let { drawLine(cor, it, aqui, 3.dp.toPx(), StrokeCap.Round) }
                anterior = aqui
            }
            pontos.forEachIndexed { i, p -> p.valor?.let { drawCircle(cor, 4.dp.toPx(), em(i, it)) } }
        }
        Pontas(com.first().rotulo, com.last().rotulo, forte = false)
    }
}

@Composable
private fun Pontas(inicio: String, fim: String, forte: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf(inicio, fim).forEach {
            Text(
                it,
                style = if (forte) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                color = if (forte) TextPrimary else TextSecondary
            )
        }
    }
}

data class ParDeBarras(val rotulo: String, val primeira: Double, val segunda: Double)

/** Duas barras por mês (recebeu e gastou). */
@Composable
fun GraficoBarras(
    pares: List<ParDeBarras>,
    nomes: Pair<String, String>,
    cores: Pair<Color, Color>,
    formatar: (Double) -> String,
    modifier: Modifier = Modifier
) {
    val maior = pares.maxOfOrNull { maxOf(it.primeira, it.segunda) } ?: return
    if (maior <= 0) return
    val grade = Border
    Column(
        modifier.fillMaxWidth().semantics {
            contentDescription = pares.joinToString {
                "${it.rotulo}: ${nomes.first} ${formatar(it.primeira)}, ${nomes.second} ${formatar(it.segunda)}"
            }
        },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Legenda(nomes.first, cores.first)
            Legenda(nomes.second, cores.second)
        }
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val vaga = size.width / pares.size
            val largura = (vaga * 0.32f).coerceAtMost(18.dp.toPx())
            val vao = 2.dp.toPx()
            val canto = CornerRadius(3.dp.toPx())
            pares.forEachIndexed { i, p ->
                val meio = vaga * i + vaga / 2
                fun barra(v: Double, x: Float, cor: Color) {
                    if (v <= 0) return
                    val h = (size.height * v / maior).toFloat().coerceAtLeast(2.dp.toPx())
                    drawRoundRect(cor, Offset(x, size.height - h), Size(largura, h), canto)
                }
                barra(p.primeira, meio - largura - vao / 2, cores.first)
                barra(p.segunda, meio + vao / 2, cores.second)
            }
            drawLine(grade, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        }
        // com muitos meses os nomes não cabem: só o primeiro e o último
        if (pares.size <= 7) Row(Modifier.fillMaxWidth()) {
            pares.forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(it.rotulo.substringBefore('/'), style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
                }
            }
        } else Pontas(pares.first().rotulo, pares.last().rotulo, forte = false)
    }
}

@Composable
private fun Legenda(texto: String, cor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).background(cor, CircleShape))
        Text(texto, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}

private val MESES = listOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")

/** "2026-12" -> "dez/26". */
fun rotuloMes(mes: String?): String {
    val n = mes?.drop(5)?.take(2)?.toIntOrNull()?.takeIf { it in 1..12 } ?: return mes.orEmpty()
    return "${MESES[n - 1]}/${mes.substring(2, 4)}"
}
