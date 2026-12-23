package br.com.alura.gestbov.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import br.com.alura.gestbov.ui.caderneta.CorAcao
import br.com.alura.gestbov.ui.caderneta.CorSobreAcao
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import java.text.Normalizer
import java.util.Locale

// ================================================================== comandos (Kotlin puro)

/** O que o peão pediu por voz. Uma fala pode trazer vários ("brinco 422 peso 350 macho"). */
sealed class ComandoVoz {
    data class Brinco(val numero: String) : ComandoVoz()
    data class Peso(val kg: Double) : ComandoVoz()
    data class Idade(val meses: Int) : ComandoVoz()
    data class Sexo(val macho: Boolean) : ComandoVoz()
    data class Raca(val nome: String) : ComandoVoz()
    object Salvar : ComandoVoz()
}

private val UNIDADES = mapOf(
    "zero" to 0, "um" to 1, "uma" to 1, "dois" to 2, "duas" to 2, "tres" to 3, "quatro" to 4,
    "cinco" to 5, "seis" to 6, "sete" to 7, "oito" to 8, "nove" to 9, "dez" to 10, "onze" to 11,
    "doze" to 12, "treze" to 13, "quatorze" to 14, "catorze" to 14, "quinze" to 15,
    "dezesseis" to 16, "dezessete" to 17, "dezoito" to 18, "dezenove" to 19
)
private val DEZENAS = mapOf(
    "vinte" to 20, "trinta" to 30, "quarenta" to 40, "cinquenta" to 50, "sessenta" to 60,
    "setenta" to 70, "oitenta" to 80, "noventa" to 90
)
private val CENTENAS = mapOf(
    "cem" to 100, "cento" to 100, "duzentos" to 200, "duzentas" to 200, "trezentos" to 300,
    "trezentas" to 300, "quatrocentos" to 400, "quatrocentas" to 400, "quinhentos" to 500,
    "quinhentas" to 500, "seiscentos" to 600, "seiscentas" to 600, "setecentos" to 700,
    "setecentas" to 700, "oitocentos" to 800, "oitocentas" to 800, "novecentos" to 900, "novecentas" to 900
)

private fun semAcento(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

private fun ehPalavraDeNumero(t: String): Boolean =
    t.all { it.isDigit() } || t in UNIDADES || t in DEZENAS || t in CENTENAS || t == "mil"

/**
 * Lê um número a partir de [inicio]: dígitos ("422", "350,5") ou por extenso
 * ("quatrocentos e vinte e dois"). Dígitos ditos um a um ("quatro dois dois") viram "422".
 * Devolve o texto do número e quantos tokens consumiu.
 */
private fun lerNumero(t: List<String>, inicio: Int): Pair<String, Int>? {
    var i = inicio
    if (i >= t.size) return null
    // dígitos já prontos, que podem vir separados ("4 2 2") ou com decimal ("350,5" / "350 virgula 5")
    if (t[i].first().isDigit()) {
        val sb = StringBuilder()
        while (i < t.size && t[i].all { c -> c.isDigit() || c == ',' || c == '.' }) {
            sb.append(t[i]); i++
            if (i < t.size && t[i] in setOf("virgula", "ponto") && i + 1 < t.size && t[i + 1].all { it.isDigit() }) {
                sb.append(','); sb.append(t[i + 1]); i += 2
                break
            }
        }
        return sb.toString() to (i - inicio)
    }
    // por extenso
    if (!ehPalavraDeNumero(t[i])) return null
    // só unidades seguidas (sem "e"): dígito a dígito
    val soDigitos = mutableListOf<Int>()
    var j = i
    while (j < t.size && (UNIDADES[t[j]] ?: 99) <= 9) { soDigitos += UNIDADES[t[j]]!!; j++ }
    if (soDigitos.size >= 2) return soDigitos.joinToString("") to (j - inicio)

    var total = 0
    var parte = 0
    var leu = false
    while (i < t.size) {
        val w = t[i]
        when {
            w == "e" && leu && i + 1 < t.size && ehPalavraDeNumero(t[i + 1]) && !t[i + 1].first().isDigit() -> { i++; continue }
            w in CENTENAS -> { parte += CENTENAS[w]!!; leu = true }
            w in DEZENAS -> { parte += DEZENAS[w]!!; leu = true }
            w in UNIDADES -> { parte += UNIDADES[w]!!; leu = true }
            w == "mil" -> { total += (if (parte == 0) 1 else parte) * 1000; parte = 0; leu = true }
            else -> break
        }
        i++
    }
    if (!leu) return null
    var texto = (total + parte).toString()
    if (i + 1 < t.size && t[i] in setOf("virgula", "ponto")) {
        lerNumero(t, i + 1)?.let { (dec, n) -> texto += ",$dec"; i += 1 + n }
    }
    return texto to (i - inicio)
}

/**
 * Interpreta uma fala do peão. Exemplos que funcionam:
 * "brinco 422", "brinco quatro dois dois", "peso trezentos e cinquenta", "peso 350 vírgula 5",
 * "idade 18 meses", "idade 2 anos", "macho", "fêmea", "raça nelore", "angus", "salvar".
 * Palavras soltas que não são comando ("preencher", "o", "de") são ignoradas.
 */
fun interpretarComandoVoz(fala: String, racas: List<String> = RACAS): List<ComandoVoz> {
    val tokens = semAcento(fala.lowercase(Locale.forLanguageTag("pt-BR")))
        .replace(Regex("(\\d)\\s*kg"), "$1 kg")
        .split(Regex("[^a-z0-9,.]+"))
        .map { it.trim('.', ',') .ifEmpty { it } }
        .filter { it.isNotBlank() && it != "," && it != "." }
    val racasNorm = racas.associateBy { semAcento(it.lowercase()) }
    val saida = mutableListOf<ComandoVoz>()
    var i = 0
    while (i < tokens.size) {
        val w = tokens[i]
        when {
            w in setOf("brinco", "brinca", "brincos", "numero") -> {
                val n = lerNumero(tokens, i + 1)
                if (n != null) {
                    saida += ComandoVoz.Brinco(n.first.filter { it.isDigit() })
                    i += 1 + n.second; continue
                }
            }
            w in setOf("peso", "pesa", "pesando") -> {
                val n = lerNumero(tokens, i + 1)
                val kg = n?.first?.replace(',', '.')?.toDoubleOrNull()
                if (n != null && kg != null) {
                    saida += ComandoVoz.Peso(kg)
                    i += 1 + n.second
                    if (i < tokens.size && tokens[i] in setOf("kg", "quilos", "quilo", "kilos")) i++
                    continue
                }
            }
            w in setOf("idade", "tem") -> {
                val n = lerNumero(tokens, i + 1)
                val valor = n?.first?.substringBefore(',')?.toIntOrNull()
                if (n != null && valor != null) {
                    i += 1 + n.second
                    val anos = i < tokens.size && tokens[i] in setOf("ano", "anos")
                    if (i < tokens.size && tokens[i] in setOf("ano", "anos", "mes", "meses")) i++
                    saida += ComandoVoz.Idade(if (anos) valor * 12 else valor)
                    continue
                }
            }
            w == "macho" || w == "boi" || w == "garrote" || w == "touro" -> saida += ComandoVoz.Sexo(true)
            w == "femea" || w == "vaca" || w == "novilha" || w == "bezerra" -> saida += ComandoVoz.Sexo(false)
            w in setOf("salvar", "salva", "gravar", "grava", "cadastrar", "pronto") -> saida += ComandoVoz.Salvar
            w in racasNorm -> saida += ComandoVoz.Raca(racasNorm.getValue(w))
        }
        i++
    }
    return saida
}

/** Frase curta para o app repetir o que entendeu ("brinco 4 2 2, peso 350 quilos"). */
fun fraseDoComando(c: List<ComandoVoz>): String = c.joinToString(", ") {
    when (it) {
        is ComandoVoz.Brinco -> "brinco " + it.numero.toCharArray().joinToString(" ")
        is ComandoVoz.Peso -> "peso ${it.kg.toString().removeSuffix(".0").replace('.', ',')} quilos"
        is ComandoVoz.Idade -> "${it.meses} meses"
        is ComandoVoz.Sexo -> if (it.macho) "macho" else "fêmea"
        is ComandoVoz.Raca -> it.nome
        ComandoVoz.Salvar -> "conferir e salvar"
    }
}

// ================================================================== reconhecimento (Android)

/** Estado do microfone para a tela. */
class ReconhecedorVoz internal constructor() {
    var ouvindo by mutableStateOf(false)
        internal set
    var erro by mutableStateOf<String?>(null)
        internal set
    internal var iniciar: () -> Unit = {}
    /** Começa a ouvir (pede a permissão do microfone na primeira vez). */
    fun ouvir() = iniciar()
}

/**
 * Reconhecimento de voz do próprio Android, em português, preferindo o offline (o curral não
 * tem internet: o pacote de português precisa estar baixado no celular). Sem biblioteca nova.
 * [onTexto] recebe as hipóteses do reconhecedor, da mais provável para a menos.
 */
@Composable
fun rememberReconhecedorVoz(onTexto: (List<String>) -> Unit): ReconhecedorVoz {
    val contexto = LocalContext.current
    val estado = remember { ReconhecedorVoz() }
    val aoTexto by rememberUpdatedState(onTexto)
    val reconhecedor = remember {
        if (SpeechRecognizer.isRecognitionAvailable(contexto)) SpeechRecognizer.createSpeechRecognizer(contexto) else null
    }
    DisposableEffect(reconhecedor) {
        reconhecedor?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { estado.ouvindo = true; estado.erro = null }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) {
                estado.ouvindo = false
                estado.erro = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Não entendi. Toque no microfone e fale de novo."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                        "Sem internet e sem o português offline. Na sede, baixe o idioma: Configurações > Google > Voz > Reconhecimento offline."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Sem permissão do microfone."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "O microfone está ocupado. Tente de novo."
                    else -> "Não deu para ouvir agora (erro $error)."
                }
            }
            override fun onResults(results: Bundle?) {
                estado.ouvindo = false
                val textos = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                if (textos.isNotEmpty()) aoTexto(textos)
            }
        })
        onDispose { runCatching { reconhecedor?.destroy() } }
    }

    fun comecar() {
        val r = reconhecedor
        if (r == null) {
            estado.erro = "Este celular não tem reconhecimento de voz."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        runCatching { r.cancel(); r.startListening(intent) }
            .onFailure { estado.erro = "Não deu para abrir o microfone." }
    }

    val pedirPermissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) comecar() else estado.erro = "Sem permissão do microfone. Dá para liberar nas configurações do Android."
    }
    estado.iniciar = {
        if (temMicrofone(contexto)) comecar() else pedirPermissao.launch(Manifest.permission.RECORD_AUDIO)
    }
    return estado
}

private fun temMicrofone(c: Context): Boolean =
    ContextCompat.checkSelfPermission(c, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Botão redondo do microfone: verde parado, amarelo enquanto ouve. */
@Composable
fun BotaoVoz(reconhecedor: ReconhecedorVoz, modifier: Modifier = Modifier) {
    FloatingActionButton(
        onClick = { reconhecedor.ouvir() },
        modifier = modifier
            .size(72.dp)
            .semantics { contentDescription = if (reconhecedor.ouvindo) "Ouvindo" else "Falar comando" },
        containerColor = if (reconhecedor.ouvindo) WarningBg else CorAcao,
        contentColor = if (reconhecedor.ouvindo) WarningText else CorSobreAcao
    ) {
        Icon(
            if (reconhecedor.ouvindo) Icons.Outlined.Mic else Icons.Outlined.MicNone,
            contentDescription = null,
            modifier = Modifier.size(34.dp)
        )
    }
}
