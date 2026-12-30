package br.com.alura.gestbov.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.api.paraDataApi
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.data.erroNaDataDaMorte
import br.com.alura.gestbov.ui.caderneta.AvisoNaPagina
import br.com.alura.gestbov.ui.caderneta.TipoAviso
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.LetraDoAppEmJanela
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary

/** Como terminou o registro da morte. */
sealed class ResultadoMorte {
    /** A base gravou. */
    object Registrada : ResultadoMorte()

    /** Está na fila do celular: ainda dá para desfazer aqui. */
    object NoCelular : ResultadoMorte()
    data class Erro(val motivo: String) : ResultadoMorte()
}

private val CAUSAS = listOf("Doença", "Cobra", "Raio", "Acidente", "Parto", "Não sei", "Outra")
private val VERMELHO = Color(0xFFA33A2E)
private const val DIA_MS = 24 * 60 * 60 * 1000L

/** Último dia em que o animal foi pesado ou tratado (yyyy-MM-dd), pelo histórico do celular. */
fun ultimoRegistroDoAnimal(brinco: String, eventos: List<Evento>): String? = eventos
    .filter {
        (it.tipo == TipoEvento.PESAGEM || it.tipo == TipoEvento.APLICACAO) &&
                it.brinco.trim().equals(brinco.trim(), ignoreCase = true) &&
                "NÃO registrada" !in it.titulo
    }
    .maxOfOrNull { it.dataHora }?.paraDataApi()

/**
 * Registrar a morte de um animal: brinco grande para conferir, dia, causa (opcional) e uma
 * confirmação. Aberta pela janela do animal lido no início e pelo fim da ficha.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RegistrarMorteFluxo(
    animal: Animal,
    eventos: List<Evento>,
    onRegistrar: (Animal, data: String, causa: String?, (ResultadoMorte) -> Unit) -> Unit,
    /** Tira da fila do celular. Recebe false se já tinha subido. */
    onDesfazer: (Animal, (Boolean) -> Unit) -> Unit,
    onFechar: () -> Unit
) {
    val agora = remember { System.currentTimeMillis() }
    val hoje = remember { agora.toDataTexto() }
    val ontem = remember { (agora - DIA_MS).toDataTexto() }
    var dataTexto by remember { mutableStateOf(hoje) }
    var outroDia by remember { mutableStateOf(false) }
    var causa by remember { mutableStateOf("") }
    var outraCausa by remember { mutableStateOf("") }
    var confirmando by remember { mutableStateOf(false) }
    var enviando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }
    var resultado by remember { mutableStateOf<ResultadoMorte?>(null) }
    var naoDesfez by remember { mutableStateOf(false) }

    val data = dataTexto.toDataOrNull()?.paraDataApi()
    val ultimo = remember(animal.brinco, eventos) { ultimoRegistroDoAnimal(animal.brinco, eventos) }
    val erroData = erroNaDataDaMorte(data, agora.paraDataApi(), ultimo)
    // sem o animal na base não há onde registrar
    val naoSubiu = animal.remotoId == null

    when (val r = resultado) {
        null -> Unit
        else -> {
            AlertDialogPadrao(
                onDismissRequest = onFechar,
                title = { Text(if (r is ResultadoMorte.NoCelular) "Guardado no celular" else "Morte registrada") },
                text = {
                    Text(
                        when {
                            naoDesfez -> "Já tinha subido para a base. Quem desfaz agora é o gerente, pelo site."
                            r is ResultadoMorte.NoCelular ->
                                "O brinco ${animal.brinco} saiu da lista. O registro sobe para a base quando tiver internet."
                            else -> "O brinco ${animal.brinco} saiu do rebanho. O histórico dele continua guardado."
                        }
                    )
                },
                confirmButton = { TextButton(onClick = onFechar) { Text("OK", color = AccentText) } },
                dismissButton = {
                    if (r is ResultadoMorte.NoCelular && !naoDesfez) TextButton(onClick = {
                        onDesfazer(animal) { desfez -> if (desfez) onFechar() else naoDesfez = true }
                    }) { Text("Desfazer", color = AccentText) }
                }
            )
            return
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!enviando) onFechar() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Surface
    ) {
        LetraDoAppEmJanela {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Registrar morte", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                br.com.alura.gestbov.ui.caderneta.Brinco(animal.brinco, largura = 112.dp)
                val detalhes = listOf(
                    animal.nome, animal.categoria,
                    animal.lote.trim().takeIf { it.isNotEmpty() }?.let { br.com.alura.gestbov.data.rotuloEstagio(it) }.orEmpty()
                ).filter { it.isNotBlank() }
                if (detalhes.isNotEmpty()) Text(
                    detalhes.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = TextSecondary
                )

                if (naoSubiu) {
                    AvisoNaPagina(
                        TipoAviso.Confira,
                        "Este animal ainda não foi enviado para a base. Espere ele subir para registrar a morte."
                    )
                    TextButton(onClick = onFechar, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Fechar", color = AccentText)
                    }
                    return@Column
                }

                Text("Quando morreu?", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChipOpcao("Hoje", !outroDia && dataTexto == hoje, { outroDia = false; dataTexto = hoje })
                    ChipOpcao("Ontem", !outroDia && dataTexto == ontem, { outroDia = false; dataTexto = ontem })
                    ChipOpcao("Outro dia", outroDia, { if (!outroDia) { outroDia = true; dataTexto = "" } })
                }
                if (outroDia) CampoData(
                    valor = dataTexto,
                    onChange = { dataTexto = it },
                    rotulo = "Dia da morte",
                    isError = dataTexto.length == 10 && erroData != null,
                    ajuda = if (dataTexto.length == 10) erroData else null
                ) else if (erroData != null) AvisoNaPagina(TipoAviso.Confira, erroData)

                Text("Causa (opcional)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CAUSAS.forEach { c -> ChipOpcao(c, causa == c, { causa = if (causa == c) "" else c }) }
                }
                if (causa == "Outra") CampoRotulado(
                    valor = outraCausa,
                    onChange = { outraCausa = it.take(120) },
                    rotulo = "Qual?"
                )

                erro?.let { AvisoNaPagina(TipoAviso.Erro, it) }

                Button(
                    onClick = { erro = null; confirmando = true },
                    enabled = erroData == null && !enviando,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VERMELHO, contentColor = Color.White)
                ) { Text(if (enviando) "Registrando…" else "Registrar morte", style = MaterialTheme.typography.titleMedium) }
                TextButton(
                    onClick = onFechar, enabled = !enviando,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Cancelar", color = AccentText) }
            }
        }
    }

    if (confirmando) AlertDialogPadrao(
        onDismissRequest = { confirmando = false },
        title = { Text("O brinco ${animal.brinco} morreu?") },
        text = { Text("Ele sai do rebanho e do estágio. Dia $dataTexto. Confira o número antes de confirmar.") },
        confirmButton = {
            TextButton(onClick = {
                val dia = data ?: return@TextButton
                confirmando = false
                enviando = true
                val motivo = (if (causa == "Outra") outraCausa else causa).trim().ifEmpty { null }
                onRegistrar(animal, dia, motivo) { r ->
                    enviando = false
                    if (r is ResultadoMorte.Erro) erro = r.motivo else resultado = r
                }
            }) { Text("Sim, registrar", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirmando = false }) { Text("Voltar", color = AccentText) } }
    )
}
