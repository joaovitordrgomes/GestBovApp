package br.com.alura.gestbov.ui.caderneta

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import br.com.alura.gestbov.ui.theme.ModoTema
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageGreen
import br.com.alura.gestbov.ui.theme.letraGrande

/** Fundo translúcido das peças em cima do verde (voltar, contador). */
private val SobreVerde = Color.White.copy(alpha = 0.16f)

/**
 * Faixa verde do topo, a mesma em todas as telas: cantos de baixo arredondados e círculos claros.
 * Os círculos são desenhados (e não Boxes) para não esticarem a altura do cabeçalho.
 */
fun Modifier.fundoCabecalho(): Modifier = this
    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
    .background(PrimaryGreen)
    .drawBehind {
        val cor = Color.White.copy(alpha = 0.07f)
        val r1 = 105.dp.toPx()
        drawCircle(cor, r1, Offset(size.width - r1 + 70.dp.toPx(), r1 - 70.dp.toPx()))
        val r2 = 55.dp.toPx()
        drawCircle(cor, r2, Offset(size.width - r2 + 20.dp.toPx(), r2 - 20.dp.toPx()))
    }

/** Cabeçalho verde das telas: voltar, título, apoio e o que a tela quiser à direita e embaixo. */
@Composable
fun CabecalhoVerde(
    titulo: String,
    subtitulo: String?,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier,
    iconeVoltar: ImageVector = Icons.AutoMirrored.Outlined.ArrowBack,
    descricaoVoltar: String = "Voltar",
    /** Escrito ao lado da seta quando sair quer dizer outra coisa (ex.: "Pausar"). */
    textoVoltar: String? = null,
    direita: @Composable RowScope.() -> Unit = {},
    embaixo: @Composable ColumnScope.() -> Unit = {}
) {
    IconesClarosNaBarraDeStatus()
    val grande = letraGrande()
    Column(
        modifier
            .fillMaxWidth()
            .fundoCabecalho()
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(SobreVerde)
                    .clickable(role = Role.Button, onClick = onVoltar)
                    .padding(horizontal = if (textoVoltar == null) 0.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                Icon(
                    iconeVoltar,
                    contentDescription = if (textoVoltar == null) descricaoVoltar else null,
                    tint = OnBrand,
                    modifier = Modifier.size(22.dp)
                )
                if (textoVoltar != null) {
                    Text(textoVoltar, style = MaterialTheme.typography.titleSmall, color = OnBrand, maxLines = 1)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    titulo,
                    style = if (grande) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium,
                    color = OnBrand,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitulo.isNullOrBlank()) {
                    Text(
                        subtitulo,
                        style = MaterialTheme.typography.bodySmall,
                        color = SageGreen,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            direita()
        }
        embaixo()
    }
}

/** Contador à direita do cabeçalho: "23/91 pesados", "4 lidos". */
@Composable
fun ContadorCabecalho(numero: Int, rotulo: String, total: Int = 0) {
    Column(
        Modifier
            .background(SobreVerde, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (total > 0) "$numero/$total" else numero.toString(),
            style = MaterialTheme.typography.headlineSmall,
            color = OnBrand,
            maxLines = 1
        )
        Text(rotulo, style = MaterialTheme.typography.labelSmall, color = SageGreen, maxLines = 1)
    }
}

/** Riscos de cinco em branco, para cima do verde. */
@Composable
fun RiscosCabecalho(feitos: Int, total: Int) {
    Spacer(Modifier.height(14.dp))
    Riscos(
        feitos = feitos.coerceAtMost(total),
        total = total,
        corFeito = Color.White,
        corFalta = Color.White.copy(alpha = 0.30f)
    )
}

/** Quantos cabeçalhos verdes estão montados. Só mexido na thread da tela. */
private var cabecalhosVerdes = 0

/**
 * Ícones da barra de status claros enquanto houver cabeçalho verde atrás dela.
 * Na troca de tela as duas ficam montadas por um instante: por isso conta, em vez de cada uma
 * devolver o valor anterior (a que sai por último deixaria os ícones escuros sobre o verde).
 */
@Composable
fun IconesClarosNaBarraDeStatus() {
    val view = LocalView.current
    if (view.isInEditMode) return
    val escuro = ModoTema.escuro
    DisposableEffect(escuro) {
        val controle = view.context.activity()?.window?.let { WindowCompat.getInsetsController(it, view) }
        cabecalhosVerdes++
        controle?.isAppearanceLightStatusBars = false
        onDispose {
            cabecalhosVerdes--
            if (cabecalhosVerdes == 0) controle?.isAppearanceLightStatusBars = !ModoTema.escuro
        }
    }
}

private fun Context.activity(): Activity? {
    var atual: Context = this
    while (atual is ContextWrapper) {
        if (atual is Activity) return atual
        atual = atual.baseContext
    }
    return null
}
