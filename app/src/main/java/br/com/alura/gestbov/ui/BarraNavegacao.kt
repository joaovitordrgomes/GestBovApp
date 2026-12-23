package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.ui.caderneta.CorAcao
import br.com.alura.gestbov.ui.caderneta.CorSobreAcao
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText

/** Abas da barra de baixo. */
enum class AbaNavegacao { INICIO, ANIMAIS, PESAR, MANEJO, ALERTAS, HISTORICO, ANOTAR }

private data class ItemAba(val aba: AbaNavegacao, val rotulo: String, val icone: ImageVector)

/**
 * As abas que o cargo vê. A do meio é a ação principal do cargo (Pesar; sem pesagem, Manejo).
 * Quem não vê alertas (peão) tem "Anotar" no lugar.
 */
fun abasDoPerfil(perfil: PerfilTelas): List<AbaNavegacao> = buildList {
    add(AbaNavegacao.INICIO)
    add(AbaNavegacao.ANIMAIS)
    if (perfil.pesagem) {
        add(AbaNavegacao.PESAR)
        if (perfil.manejo) add(AbaNavegacao.MANEJO)
    } else {
        add(AbaNavegacao.MANEJO)
        if (perfil.historico) add(AbaNavegacao.HISTORICO)
    }
    if (perfil.alertas) add(AbaNavegacao.ALERTAS) else if (perfil.anotacoes) add(AbaNavegacao.ANOTAR)
}

private fun itemDe(aba: AbaNavegacao) = when (aba) {
    AbaNavegacao.INICIO -> ItemAba(aba, "Início", Icons.Outlined.Home)
    AbaNavegacao.ANIMAIS -> ItemAba(aba, "Animais", Icons.AutoMirrored.Outlined.FormatListBulleted)
    AbaNavegacao.PESAR -> ItemAba(aba, "Pesar", Icons.Outlined.Scale)
    AbaNavegacao.MANEJO -> ItemAba(aba, "Manejo", Icons.Outlined.Vaccines)
    AbaNavegacao.ALERTAS -> ItemAba(aba, "Alertas", Icons.Outlined.NotificationsNone)
    AbaNavegacao.HISTORICO -> ItemAba(aba, "Histórico", Icons.Outlined.History)
    AbaNavegacao.ANOTAR -> ItemAba(aba, "Anotar", Icons.Outlined.EditNote)
}

/**
 * Barra de navegação de baixo. A aba do meio (a ação principal do cargo) é um botão redondo
 * verde, maior que as outras. [alertas] mostra o selo na aba Alertas.
 */
@Composable
fun BarraNavegacao(
    abas: List<AbaNavegacao>,
    atual: AbaNavegacao?,
    onEscolher: (AbaNavegacao) -> Unit,
    modifier: Modifier = Modifier,
    alertas: Int = 0
) {
    val meio = abas.size / 2
    Column(modifier.fillMaxWidth().background(Surface)) {
        HorizontalDivider(color = Border)
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            abas.forEachIndexed { i, aba ->
                val item = itemDe(aba)
                val ativo = aba == atual
                val principal = i == meio && (aba == AbaNavegacao.PESAR || aba == AbaNavegacao.MANEJO)
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                        .clickable(role = Role.Tab, onClick = { onEscolher(aba) })
                        .semantics {
                            selected = ativo
                            contentDescription = item.rotulo + if (aba == AbaNavegacao.ALERTAS && alertas > 0) ", $alertas pedem atenção" else ""
                        }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (principal) {
                        // botão de destaque: sobe um pouco sobre a barra
                        Box(
                            Modifier
                                .offset(y = (-10).dp)
                                .size(56.dp)
                                .background(CorAcao, CircleShape)
                                .border(4.dp, Background, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(item.icone, contentDescription = null, tint = CorSobreAcao, modifier = Modifier.size(28.dp))
                        }
                        Text(
                            item.rotulo,
                            modifier = Modifier.offset(y = (-8).dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (ativo) AccentText else TextSecondary,
                            maxLines = 1
                        )
                    } else {
                        Box(
                            Modifier
                                .size(width = 56.dp, height = 30.dp)
                                .background(if (ativo) SageSurface else Surface, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (aba == AbaNavegacao.ALERTAS && alertas > 0) {
                                BadgedBox(badge = {
                                    Badge(containerColor = WarningText, contentColor = WarningBg) {
                                        Text(if (alertas > 9) "9+" else alertas.toString())
                                    }
                                }) {
                                    Icon(item.icone, contentDescription = null, tint = if (ativo) AccentText else TextSecondary, modifier = Modifier.size(24.dp))
                                }
                            } else {
                                Icon(item.icone, contentDescription = null, tint = if (ativo) AccentText else TextSecondary, modifier = Modifier.size(24.dp))
                            }
                        }
                        Text(
                            item.rotulo,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (ativo) AccentText else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
