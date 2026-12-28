package br.com.alura.gestbov.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.SituacaoVinculo
import br.com.alura.gestbov.data.animalPeloBrinco
import br.com.alura.gestbov.data.avaliarVinculo
import br.com.alura.gestbov.data.donoDoChip
import br.com.alura.gestbov.data.chipValido
import br.com.alura.gestbov.data.normalizarChip
import br.com.alura.gestbov.data.DIGITOS_RFID
import br.com.alura.gestbov.ui.theme.AccentText
import br.com.alura.gestbov.ui.theme.Background
import br.com.alura.gestbov.ui.theme.DangerBg
import br.com.alura.gestbov.ui.theme.DangerText
import br.com.alura.gestbov.ui.theme.OnBrand
import br.com.alura.gestbov.ui.theme.PrimaryGreen
import br.com.alura.gestbov.ui.theme.SageSurface
import br.com.alura.gestbov.ui.theme.SuccessBg
import br.com.alura.gestbov.ui.theme.SuccessText
import br.com.alura.gestbov.ui.theme.Surface
import br.com.alura.gestbov.ui.theme.TextPrimary
import br.com.alura.gestbov.ui.theme.TextSecondary
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText

/** Um vínculo feito nesta tela (para a lista e para o "Desfazer" de uma troca). */
private data class VinculoFeito(val animalId: Long, val brinco: String, val chip: String, val chipAntigo: String?)

/**
 * Vincular chip (RFID) e brinco, nas duas ordens:
 *  - passa o bastão no chip e depois fala/digita o brinco; ou
 *  - escolhe o brinco e depois passa o bastão.
 * Com os dois, a tela mostra o que vai acontecer (vincular, trocar o chip antigo, ou chip de outro
 * animal) e só grava no "Vincular" (ou "confirmar" por voz). Grava pela mesma edição da ficha:
 * funciona sem internet e sobe na sincronização.
 */
@Composable
fun VincularRfidScreen(
    animais: List<Animal>,
    bastao: BastaoBluetooth?,
    /** Grava o chip no animal: devolve null se salvou, ou a mensagem de erro. */
    onVincular: (animal: Animal, rfid: String, aoTerminar: (String?) -> Unit) -> Unit,
    onVoltar: () -> Unit,
    modifier: Modifier = Modifier,
    /** Chip lido em outra tela que não era de ninguém: entra já preenchido (uma vez). */
    rfidInicial: String? = null,
    onRfidInicialUsado: () -> Unit = {}
) {
    val fala = rememberFalaPesagem()
    val som = rememberFeedbackLeitura()

    var chip by rememberSaveable { mutableStateOf<String?>(null) }
    var animalId by rememberSaveable { mutableStateOf<Long?>(null) }
    var brincoDigitado by rememberSaveable { mutableStateOf("") }
    var chipDigitado by rememberSaveable { mutableStateOf("") }
    var gravando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // texto, erro
    val feitos = remember { mutableStateListOf<VinculoFeito>() }

    val animal = animalId?.let { id -> animais.firstOrNull { it.id == id } }
    val situacao = avaliarVinculo(animais, chip, animal)

    fun soletrar(n: String) = n.toCharArray().joinToString(" ")
    fun avisar(texto: String, erro: Boolean = false) {
        aviso = texto to erro
    }

    fun lerChip(codigo: String) {
        val c = normalizarChip(codigo)
        if (c.isEmpty() || gravando) return
        chip = c
        chipDigitado = ""
        val dono = donoDoChip(animais, c)
        val atual = animalId?.let { id -> animais.firstOrNull { it.id == id } }
        when {
            dono != null && atual == null -> {
                avisar("Este chip já é do brinco ${dono.brinco}.")
                fala.falar("Este chip já é do brinco ${soletrar(dono.brinco)}")
            }
            dono != null && dono.id != atual?.id -> {
                avisar("Este chip já é do brinco ${dono.brinco}. Não dá para usar em outro animal.", erro = true)
                som.erro()
                fala.falar("Atenção. Este chip já é do brinco ${soletrar(dono.brinco)}")
            }
            !chipValido(c) -> {
                avisar("O código $c não tem os $DIGITOS_RFID dígitos do brinco eletrônico. Passe o bastão de novo.", erro = true)
                som.erro()
                fala.falar("Chip com número errado. Passe de novo.")
            }
            atual == null -> {
                avisar("Chip novo. Agora fale ou digite o brinco do animal.")
                fala.falar("Chip novo. Fale o brinco.")
            }
            else -> fala.falar("Chip lido. Vincular ao brinco ${soletrar(atual.brinco)}? Diga confirmar.")
        }
    }

    /** Devolve o animal achado (ou null, com o aviso). */
    fun escolherBrinco(brinco: String): Animal? {
        val b = brinco.trim()
        if (b.isEmpty() || gravando) return null
        val achado = animalPeloBrinco(animais, b)
        if (achado == null) {
            avisar("O brinco $b não está cadastrado.", erro = true)
            som.erro()
            return null
        }
        animalId = achado.id
        brincoDigitado = ""
        avisar(
            if (chip == null) "Brinco ${achado.brinco} escolhido. Agora passe o bastão no chip."
            else "Confira e toque em Vincular."
        )
        return achado
    }

    fun limpar() {
        chip = null; animalId = null; brincoDigitado = ""; chipDigitado = ""; aviso = null
    }

    fun vincular() {
        val a = animal ?: return
        val c = chip ?: return
        val s = avaliarVinculo(animais, c, a)
        if (s !is SituacaoVinculo.Livre && s !is SituacaoVinculo.Troca) return
        val antigo = (s as? SituacaoVinculo.Troca)?.chipAntigo
        gravando = true
        onVincular(a, c) { erro ->
            gravando = false
            if (erro == null) {
                feitos.add(0, VinculoFeito(a.id, a.brinco, c, antigo))
                som.cadastrado()
                fala.falar("Vinculado ao brinco ${soletrar(a.brinco)}. Pode passar o próximo.")
                chip = null; animalId = null
                avisar("Chip vinculado ao brinco ${a.brinco}.${if (antigo != null) " O chip antigo ($antigo) saiu." else ""}")
            } else {
                som.erro()
                fala.falar("Não deu para vincular.")
                avisar(erro, erro = true)
            }
        }
    }

    /** Só a troca tem desfazer: o app não apaga o chip de um animal (a base não deixa ficar sem). */
    fun desfazer(v: VinculoFeito) {
        val antigo = v.chipAntigo ?: return
        val a = animais.firstOrNull { it.id == v.animalId } ?: return
        gravando = true
        onVincular(a, antigo) { erro ->
            gravando = false
            if (erro == null) {
                feitos.remove(v)
                avisar("Voltou o chip antigo do brinco ${v.brinco}.")
            } else avisar(erro, erro = true)
        }
    }

    OuvirBastao(bastao = bastao, jaCadastrado = { donoDoChip(animais, it) != null }) { codigo -> lerChip(codigo) }
    LaunchedEffect(rfidInicial) {
        val c = rfidInicial
        if (c != null) {
            onRfidInicialUsado()
            lerChip(c)
        }
    }

    // ------------------------------------------------------------------ comando por voz
    val voz = rememberVozDaTela(
        acoes = AcoesVoz(
            exemplo = "brinco 422",
            palavras = listOf("vincular", "trocar"),
            palavra = { _ ->
                when (avaliarVinculo(animais, chip, animalId?.let { id -> animais.firstOrNull { it.id == id } })) {
                    SituacaoVinculo.Livre, is SituacaoVinculo.Troca -> { vincular(); RespostaVoz.Ok(null) }
                    else -> RespostaVoz.Erro("Ainda não dá para vincular.")
                }
            },
            brinco = { n ->
                val a = escolherBrinco(n)
                if (a == null) RespostaVoz.Erro("O brinco ${soletrar(n)} não está cadastrado.")
                else when (val s = avaliarVinculo(animais, chip, a)) {
                    SituacaoVinculo.Incompleto -> RespostaVoz.Ok("Brinco ${soletrar(a.brinco)}. Passe o bastão no chip.")
                    SituacaoVinculo.Livre -> RespostaVoz.Ok("Vincular o chip ao brinco ${soletrar(a.brinco)}? Diga confirmar.")
                    is SituacaoVinculo.Troca -> RespostaVoz.Ok("O brinco ${soletrar(a.brinco)} já tem outro chip. Diga confirmar para trocar.")
                    SituacaoVinculo.JaVinculado -> RespostaVoz.Ok("Este chip já é do brinco ${soletrar(a.brinco)}.")
                    is SituacaoVinculo.DeOutro -> RespostaVoz.Erro("Este chip já é do brinco ${soletrar(s.brinco)}.")
                    SituacaoVinculo.ChipInvalido -> RespostaVoz.Erro("O número do chip está errado. Passe o bastão de novo.")
                }
            },
            confirmar = {
                when (avaliarVinculo(animais, chip, animalId?.let { id -> animais.firstOrNull { it.id == id } })) {
                    SituacaoVinculo.Livre, is SituacaoVinculo.Troca -> { vincular(); RespostaVoz.Ok(null) }
                    SituacaoVinculo.Incompleto ->
                        RespostaVoz.Erro(if (chip == null) "Passe o bastão no chip primeiro." else "Fale o brinco primeiro.")
                    SituacaoVinculo.JaVinculado -> RespostaVoz.Ok("Já está vinculado.")
                    is SituacaoVinculo.DeOutro -> RespostaVoz.Erro("Este chip é de outro animal.")
                    SituacaoVinculo.ChipInvalido -> RespostaVoz.Erro("O número do chip está errado. Passe o bastão de novo.")
                }
            },
            cancelar = { limpar(); RespostaVoz.Ok("Limpei. Passe o bastão ou fale o brinco.") },
            desfazer = {
                val ultimo = feitos.firstOrNull()
                when {
                    ultimo == null -> RespostaVoz.Erro("Não tem vínculo para desfazer.")
                    ultimo.chipAntigo == null ->
                        RespostaVoz.Erro("Esse brinco não tinha chip antes. Para corrigir, vincule o chip certo nele.")
                    else -> { desfazer(ultimo); RespostaVoz.Ok("Voltando o chip antigo do brinco ${soletrar(ultimo.brinco)}") }
                }
            }
        ),
        mostrar = { texto, erro -> avisar(texto, erro) }
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Background,
        floatingActionButton = { BotaoVoz(voz) },
        topBar = {
            CabecalhoManejo(
                titulo = "Vincular chip",
                subtitulo = "RFID e brinco",
                aplicados = feitos.size,
                onVoltar = onVoltar,
                rotuloContador = "vinculados"
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            aviso?.let { (texto, erro) ->
                item {
                    Text(
                        texto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (erro) DangerBg else SageSurface, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (erro) DangerText else TextPrimary
                    )
                }
            }

            // ------------------------------------------------ 1. chip
            item {
                CaixaVinculo(titulo = "Chip (RFID)") {
                    val c = chip
                    if (c == null) {
                        Text("Passe o bastão no brinco eletrônico.", style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = chipDigitado,
                                onValueChange = { chipDigitado = it },
                                modifier = Modifier.visivelComTeclado().weight(1f),
                                singleLine = true,
                                label = { Text("Ou digite o número do chip") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { if (chipDigitado.isNotBlank()) lerChip(chipDigitado) }),
                                colors = gestbovFieldColors()
                            )
                            TextButton(onClick = { lerChip(chipDigitado) }, enabled = chipDigitado.isNotBlank()) {
                                Text("Usar", color = AccentText)
                            }
                        }
                    } else {
                        Text(c, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextPrimary)
                        val dono = donoDoChip(animais, c)
                        Text(
                            dono?.let { "Já é do brinco ${it.brinco}" } ?: "Chip novo, sem animal",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (dono == null) SuccessText else TextSecondary
                        )
                        TextButton(onClick = { chip = null }) { Text("Ler outro chip", color = AccentText) }
                    }
                }
            }

            // ------------------------------------------------ 2. brinco
            item {
                CaixaVinculo(titulo = "Brinco visual") {
                    val a = animal
                    if (a == null) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = brincoDigitado,
                                onValueChange = { brincoDigitado = it },
                                modifier = Modifier.visivelComTeclado().weight(1f),
                                singleLine = true,
                                label = { Text("Brinco") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { escolherBrinco(brincoDigitado) }),
                                colors = gestbovFieldColors()
                            )
                            Button(
                                onClick = { escolherBrinco(brincoDigitado) },
                                enabled = brincoDigitado.isNotBlank(),
                                modifier = Modifier.heightIn(min = 56.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                            ) { Text("Escolher") }
                        }
                    } else {
                        Text("Brinco ${a.brinco}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(
                            listOfNotNull(
                                a.categoria.trim().ifEmpty { null },
                                a.lote.trim().ifEmpty { null }?.let { br.com.alura.gestbov.data.rotuloEstagio(it) },
                                a.rfid?.trim()?.ifEmpty { null }?.let { "chip atual $it" } ?: "sem chip"
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        TextButton(onClick = { animalId = null }) { Text("Trocar brinco", color = AccentText) }
                    }
                }
            }

            // ------------------------------------------------ 3. o que vai acontecer
            item {
                when (val s = situacao) {
                    SituacaoVinculo.Incompleto -> Unit
                    SituacaoVinculo.JaVinculado -> Faixa("Este chip já é do brinco ${animal?.brinco}. Nada a fazer.", SuccessBg, SuccessText)
                    SituacaoVinculo.ChipInvalido -> Faixa(
                        "O chip precisa ter $DIGITOS_RFID dígitos (o número do brinco eletrônico). Passe o bastão de novo ou confira o número digitado.",
                        DangerBg, DangerText
                    )
                    is SituacaoVinculo.DeOutro -> Faixa(
                        "Este chip já é do brinco ${s.brinco}. Um chip só pode ser de um animal: confira se leu o brinco certo.",
                        DangerBg, DangerText
                    )
                    SituacaoVinculo.Livre, is SituacaoVinculo.Troca -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (s is SituacaoVinculo.Troca) Faixa(
                            "O brinco ${animal?.brinco} já tem o chip ${s.chipAntigo}. Vincular troca o antigo pelo novo.",
                            WarningBg, WarningText
                        )
                        Button(
                            onClick = { vincular() },
                            enabled = !gravando,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = OnBrand)
                        ) {
                            Text(
                                if (gravando) "Gravando…"
                                else if (s is SituacaoVinculo.Troca) "Trocar chip do brinco ${animal?.brinco}"
                                else "Vincular chip ao brinco ${animal?.brinco}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }

            if (chip != null || animal != null) {
                item { TextButton(onClick = { limpar() }) { Text("Limpar e começar de novo", color = TextSecondary) } }
            }

            // ------------------------------------------------ vinculados agora
            if (feitos.isNotEmpty()) {
                item { Text("Vinculados agora (${feitos.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary) }
                items(feitos, key = { "${it.animalId}_${it.chip}" }) { v ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Surface, RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Brinco ${v.brinco}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(
                                "chip ${v.chip}" + (v.chipAntigo?.let { " (era $it)" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        if (v.chipAntigo != null) {
                            TextButton(onClick = { desfazer(v) }, enabled = !gravando) { Text("Desfazer", color = AccentText) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CaixaVinculo(titulo: String, conteudo: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(titulo.uppercase(), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        conteudo()
    }
}

@Composable
private fun Faixa(texto: String, fundo: androidx.compose.ui.graphics.Color, cor: androidx.compose.ui.graphics.Color) {
    Text(
        texto,
        modifier = Modifier
            .fillMaxWidth()
            .background(fundo, RoundedCornerShape(14.dp))
            .padding(14.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = cor
    )
}
