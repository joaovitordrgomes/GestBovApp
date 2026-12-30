package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.balanca.BalancaBluetooth
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.ui.theme.AccentIcon
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.Border
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import java.util.Locale

/** Tela exclusiva para consultar e controlar os dispositivos de campo. */
@Composable
fun CentralCampoScreen(
    bastao: BastaoBluetooth,
    balanca: BalancaBluetooth,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier,
    /** Só cargo dev vê o "Testar aparelho": para o cliente não serve. */
    modoDesenvolvedor: Boolean = false
) {
    var testando by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableStateOf(false)
    }
    if (testando && modoDesenvolvedor) {
        androidx.activity.compose.BackHandler { testando = false }
        TestarAparelhoScreen(bastao, balanca, onVoltar = { testando = false }, modifier = modifier)
        return
    }
    val estadoBastao by bastao.estado.collectAsStateWithLifecycle()
    val estadoBalanca by balanca.estado.collectAsStateWithLifecycle()
    val pesoAoVivo by balanca.aoVivo.collectAsStateWithLifecycle()
    val ultimaLeituraBastao by bastao.ultimaComunicacao.collectAsStateWithLifecycle()
    val ultimaLeituraBalanca by balanca.ultimaComunicacao.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize().background(Background)) {
        br.com.alura.gestbov.ui.caderneta.CabecalhoVerde(
            titulo = "Bastão e balança",
            subtitulo = "O que está ligado e o que fazer quando desliga",
            onVoltar = onVoltar
        )

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.alvoTour("central.equipamentos"),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Border),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Bastão RFID", style = MaterialTheme.typography.titleMedium, color = AccentText)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.Sensors, null, tint = AccentIcon, modifier = Modifier.size(26.dp))
                            Column(Modifier.weight(1f)) {
                                val nome = estadoBastao.nome ?: if (bastao.enderecoSalvo != null) "Dispositivo salvo" else "Nenhum dispositivo configurado"
                                Text(nome, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(statusBluetooth(estadoBastao.status), ultimaLeituraBastao?.let { "Última leitura ${tempoRelativo(it)}" }).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (estadoBastao.status == StatusBastao.CONECTADO) SuccessText else TextSecondary
                                )
                            }
                            BotaoBastao(bastao, compacto = true)
                        }
                        androidx.compose.material3.HorizontalDivider(color = Border)
                        Text("Balança", style = MaterialTheme.typography.titleMedium, color = AccentText)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.Scale, null, tint = AccentIcon, modifier = Modifier.size(26.dp))
                            Column(Modifier.weight(1f)) {
                                val nome = estadoBalanca.nome ?: if (balanca.enderecoSalvo != null) "Dispositivo salvo" else "Nenhum dispositivo configurado"
                                Text(nome, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val pesoInfo = pesoAoVivo?.let { "Peso recebido: ${"%.1f".format(Locale.forLanguageTag("pt-BR"), it.kg)} kg" }
                                val comunicacao = ultimaLeituraBalanca?.let { "Última comunicação ${tempoRelativo(it)}" }
                                Text(
                                    listOfNotNull(statusBluetooth(estadoBalanca.status), pesoInfo, comunicacao).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (estadoBalanca.status == StatusBastao.CONECTADO) SuccessText else TextSecondary
                                )
                            }
                            BotaoBalanca(balanca, compacto = true)
                        }
                    }
                }
            }
            if (modoDesenvolvedor) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Bastão ou balança de outra marca? Teste antes de usar no curral.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    androidx.compose.material3.OutlinedButton(
                        onClick = { testando = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AccentIcon)
                    ) { Text("Testar aparelho", style = MaterialTheme.typography.titleSmall, color = AccentText) }
                }
            }
        }
    }
}

private fun statusBluetooth(status: StatusBastao): String = when (status) {
    StatusBastao.CONECTADO -> "Conectado"
    StatusBastao.CONECTANDO -> "Conectando…"
    StatusBastao.RECONECTANDO -> "Reconectando…"
    StatusBastao.BLUETOOTH_DESLIGADO -> "Bluetooth desligado"
    StatusBastao.SEM_PERMISSAO -> "Permissão necessária"
    StatusBastao.DESCONECTADO -> "Desconectado"
}

private fun tempoRelativo(millis: Long): String {
    val segundos = ((System.currentTimeMillis() - millis).coerceAtLeast(0L) / 1_000L)
    return when {
        segundos < 5 -> "agora"
        segundos < 60 -> "há ${segundos}s"
        segundos < 3_600 -> "há ${segundos / 60} min"
        else -> "há ${segundos / 3_600} h"
    }
}