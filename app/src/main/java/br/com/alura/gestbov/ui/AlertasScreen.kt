package br.com.alura.gestbov.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AssignmentLate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText

/**
 * Central de notificações: cartões iguais aos do celular, separados pelo que pedem de quem lê.
 *
 * [alertas] já vem sem os que o usuário dispensou (no X ou arrastando); [ocultos] diz quantos
 * estão escondidos, e [onMostrarOcultos] traz todos de volta. [onResolver] leva para onde o
 * alerta se resolve.
 */
@Composable
fun AlertasScreen(
    alertas: List<AlertaCampo>,
    ocultos: Int,
    online: Boolean,
    onResolver: (AlertaCampo) -> Unit,
    onAbrirItem: (ItemAlerta) -> Unit,
    onDispensar: (AlertaCampo) -> Unit,
    onMostrarOcultos: () -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier,
    perfil: PerfilTelas = PerfilTelas.COMPLETO
) {
    // a chave da lista é a assinatura: dois alertas idênticos travariam a tela
    val visiveis = alertas.distinctBy { it.assinatura() }
    val limpaveis = visiveis.filter { it.gravidade != Gravidade.CRITICA }

    Column(modifier.fillMaxSize().background(Background)) {
        br.com.alura.gestbov.ui.caderneta.CabecalhoVerde(
            titulo = "Alertas",
            subtitulo = when (val n = visiveis.quePedemAtencao()) {
                0 -> "Nada para resolver agora"
                1 -> "1 para resolver"
                else -> "$n para resolver"
            },
            onVoltar = onVoltar
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (visiveis.isEmpty()) item(key = "vazio") { SemAlertas(ocultos) }

            Gravidade.entries.forEach { g ->
                val doGrupo = visiveis.filter { it.gravidade == g }
                if (doGrupo.isNotEmpty()) {
                    item(key = "grupo-${g.name}") {
                        Text(
                            text = when (g) {
                                Gravidade.CRITICA -> "Resolver agora"
                                Gravidade.ATENCAO -> "Fique de olho"
                                Gravidade.INFO -> "Só para saber"
                            },
                            modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary
                        )
                    }
                    items(doGrupo, key = { it.assinatura() }) { alerta ->
                        Arrastavel(onDispensar = { onDispensar(alerta) }) {
                            CartaoNotificacao(
                                alerta = alerta,
                                acao = alerta.acao(online, perfil),
                                onAcao = { onResolver(alerta) },
                                onDispensar = { onDispensar(alerta) },
                                onAbrirItem = onAbrirItem
                            )
                        }
                    }
                }
            }

            if (limpaveis.size > 1 || ocultos > 0) item(key = "rodape") {
                LinhaQuebravel(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // os de "Resolver agora" ficam: limpar sem querer esconderia dado preso no celular
                    if (limpaveis.size > 1) TextButton(
                        onClick = { limpaveis.forEach(onDispensar) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text("Limpar avisos", color = AccentText) }
                    if (ocultos > 0) TextButton(
                        onClick = onMostrarOcultos,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (ocultos == 1) "Mostrar 1 dispensado" else "Mostrar $ocultos dispensados", color = AccentText)
                    }
                }
            }
        }
    }
}

@Composable
private fun SemAlertas(ocultos: Int) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(72.dp).background(SageSurface, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.NotificationsNone, contentDescription = null, tint = AccentText, modifier = Modifier.size(34.dp))
        }
        Text("Nenhum alerta", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(
            if (ocultos > 0) "Os que você dispensou continuam escondidos." else "Quando algo precisar de você, aparece aqui.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

/** Arrastar para qualquer lado dispensa, como nas notificações do celular. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Arrastavel(onDispensar: () -> Unit, conteudo: @Composable () -> Unit) {
    val estado = rememberSwipeToDismissBoxState(
        confirmValueChange = { valor ->
            (valor != SwipeToDismissBoxValue.Settled).also { if (it) onDispensar() }
        }
    )
    // sem fundo: o cartão só desliza para fora
    SwipeToDismissBox(state = estado, backgroundContent = {}) { conteudo() }
}

/** Cor e rótulo falado de cada gravidade (a cor nunca é a única pista: o grupo e o texto dizem). */
private data class EstiloAlerta(val fundo: Color, val cor: Color, val rotulo: String)

@Composable
private fun estiloDe(g: Gravidade): EstiloAlerta = when (g) {
    Gravidade.CRITICA -> EstiloAlerta(DangerBg, DangerText, "Urgente")
    Gravidade.ATENCAO -> EstiloAlerta(WarningBg, WarningText, "Atenção")
    Gravidade.INFO -> EstiloAlerta(SageSurface, AccentText, "Informação")
}

private fun iconeDe(tipo: TipoAlerta): ImageVector = when (tipo) {
    TipoAlerta.CADASTRO_RECUSADO -> Icons.Outlined.AssignmentLate
    TipoAlerta.ENVIO_FALHOU -> Icons.Outlined.SyncProblem
    TipoAlerta.PESAGEM_INCOMPLETA -> Icons.Outlined.Scale
    TipoAlerta.CARENCIA -> Icons.Outlined.Vaccines
    TipoAlerta.EQUIPAMENTO -> Icons.Outlined.Sensors
    TipoAlerta.AGUARDANDO_ENVIO -> Icons.Outlined.CloudUpload
    TipoAlerta.SEM_INTERNET -> Icons.Outlined.CloudOff
}

/**
 * Um alerta com cara de notificação: ícone na bolinha colorida, título, uma frase e a ação.
 * Tocar no cartão faz o mesmo que o botão.
 *
 * [onAbrirItem] null = versão compacta da tela inicial: sem botão nem lista, só o toque.
 */
@Composable
fun CartaoNotificacao(
    alerta: AlertaCampo,
    acao: String?,
    onAcao: () -> Unit,
    onDispensar: () -> Unit,
    modifier: Modifier = Modifier,
    onAbrirItem: ((ItemAlerta) -> Unit)? = null
) {
    val estilo = estiloDe(alerta.gravidade)
    var aberto by rememberSaveable(alerta.assinatura()) { mutableStateOf(false) }
    val compacto = onAbrirItem == null
    val temLista = !compacto && alerta.itens.size > 1
    val aoTocar: () -> Unit = { if (temLista) aberto = !aberto else onAcao() }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Surface),
        border = BorderStroke(1.dp, if (alerta.gravidade == Gravidade.CRITICA) estilo.cor.copy(alpha = 0.5f) else Border),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (acao != null) Modifier.clickable(onClickLabel = acao, onClick = aoTocar) else Modifier)
                .padding(start = 14.dp, top = if (compacto) 6.dp else 12.dp, bottom = if (compacto) 6.dp else 4.dp),
            verticalAlignment = if (compacto) Alignment.CenterVertically else Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.padding(top = if (compacto) 0.dp else 2.dp).size(if (compacto) 38.dp else 42.dp).background(estilo.fundo, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(iconeDe(alerta.tipo), contentDescription = null, tint = estilo.cor, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(bottom = if (acao == null && !compacto) 10.dp else 0.dp)) {
                Text(
                    alerta.titulo,
                    modifier = Modifier.semantics { contentDescription = "${estilo.rotulo}: ${alerta.titulo}" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
                Text(
                    // um item só: o dia dele vem na frente; com vários, cada linha tem o seu
                    listOfNotNull(alerta.itens.singleOrNull()?.quando?.let { haQuantosDias(it) }, alerta.detalhe).joinToString(" · "),
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = if (compacto) 1 else 4,
                    overflow = TextOverflow.Ellipsis
                )
                if (acao != null && !compacto) TextButton(
                    onClick = aoTocar,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        if (temLista && aberto) "Fechar lista" else acao,
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentText
                    )
                }
            }
            IconButton(onClick = onDispensar, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "Dispensar: ${alerta.titulo}",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (temLista && aberto) alerta.itens.forEach { item ->
            HorizontalDivider(color = Border)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "Abrir") { onAbrirItem?.invoke(item) }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.titulo, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    val linha = listOfNotNull(item.quando?.let { haQuantosDias(it) }, item.texto.ifBlank { null }).joinToString(" · ")
                    if (linha.isNotEmpty()) {
                        Text(linha, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                Text("Abrir", style = MaterialTheme.typography.labelLarge, color = AccentText)
            }
        }
    }
}
