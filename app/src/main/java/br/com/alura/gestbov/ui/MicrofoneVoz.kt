package br.com.alura.gestbov.ui

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.com.alura.gestbov.ui.caderneta.CorAcao
import br.com.alura.gestbov.ui.caderneta.CorSobreAcao
import br.com.alura.gestbov.ui.theme.Aparencia
import br.com.alura.gestbov.ui.theme.WarningBg
import br.com.alura.gestbov.ui.theme.WarningText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Microfone que fica LIGADO: o peão toca uma vez e pode largar o celular. A cada frase o
 * Android devolve o texto e o app volta a ouvir sozinho, até o peão tocar de novo, falar
 * "parar de ouvir" ou sair da tela.
 *
 * Silêncio e barulho sem fala não são erro: ele só volta a ouvir, sem som. Erros de verdade
 * (sem permissão, sem o português offline e sem internet) desligam o microfone e avisam em
 * [erro], para a tela tocar o alerta.
 *
 * Do Android 13 em diante o microfone não fecha entre uma frase e outra (EscutaContinua.kt).
 */
class MicrofoneVoz internal constructor() {
    /** O peão ligou o microfone (fica ligado entre uma frase e outra). */
    var ligado by mutableStateOf(false)
        internal set
    /** O Android está ouvindo agora (entre uma frase e outra fica false por um instante). */
    var ouvindo by mutableStateOf(false)
        internal set
    /** Último problema que desligou ou atrapalhou o microfone (a tela mostra e apita). */
    var erro by mutableStateOf<String?>(null)
        internal set

    internal var aoLigar: () -> Unit = {}
    internal var aoDesligar: () -> Unit = {}
    @Volatile
    internal var pausaAte = 0L
    internal var continua = false

    fun alternar() = if (ligado) desligar() else aoLigar()
    fun desligar() = aoDesligar()

    /**
     * Não ouvir por [ms] (enquanto o app fala ou apita, para não ouvir a si mesmo). Com o narrador
     * desligado o app só apita: esperar o tempo da fala deixava o microfone surdo à toa. Na escuta
     * contínua nem o bipe precisa: calar o microfone comia o começo da frase seguinte.
     */
    fun pausar(ms: Long) {
        val espera = when {
            Aparencia.falarPesagem -> ms
            continua -> return
            else -> minOf(ms, ESPERA_DO_BIPE_MS)
        }
        pausaAte = maxOf(pausaAte, SystemClock.elapsedRealtime() + espera)
    }
}

private const val ERRO_MUITOS_PEDIDOS = 10   // SpeechRecognizer.ERROR_TOO_MANY_REQUESTS (API 31)
private const val ERRO_SERVIDOR_CAIU = 11    // ERROR_SERVER_DISCONNECTED (API 31)
private const val ERRO_IDIOMA = 12           // ERROR_LANGUAGE_NOT_SUPPORTED (API 31)
private const val ERRO_IDIOMA_INDISPONIVEL = 13 // ERROR_LANGUAGE_UNAVAILABLE (API 31)

/** Depois de tantos erros seguidos (que não são silêncio) o microfone desliga e avisa. */
private const val MAXIMO_ERROS_SEGUIDOS = 5

private const val ESPERA_DO_BIPE_MS = 300L

/** Sessão contínua que acaba antes disto sem ouvir nada conta como erro. */
private const val SESSAO_CURTA_MS = 1_500L

@Composable
fun rememberMicrofoneVoz(onTexto: (List<String>) -> Unit): MicrofoneVoz {
    val contexto = LocalContext.current
    val view = LocalView.current
    val escopo = rememberCoroutineScope()
    val estado = remember { MicrofoneVoz() }
    val aoTexto by rememberUpdatedState(onTexto)
    val reconhecedor = remember {
        if (SpeechRecognizer.isRecognitionAvailable(contexto)) SpeechRecognizer.createSpeechRecognizer(contexto) else null
    }
    var reinicio by remember { mutableStateOf<Job?>(null) }
    var errosSeguidos by remember { mutableStateOf(0) }

    val intent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            // frase com pausa no meio ("brinco 422 ... peso 350") não corta tão cedo
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_500L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_200L)
    }

    var escuta by remember { mutableStateOf<EscutaContinua?>(null) }
    var sessaoDesde by remember { mutableStateOf(0L) }

    fun pararEscuta() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) escuta?.parar()
        escuta = null
        estado.continua = false
    }

    fun parar(motivo: String?) {
        reinicio?.cancel()
        pararEscuta()
        estado.ligado = false
        estado.ouvindo = false
        runCatching { reconhecedor?.cancel() }
        if (motivo != null) estado.erro = motivo
        view.keepScreenOn = false
    }

    fun ouvirDeNovo(esperaMinima: Long) {
        reinicio?.cancel()
        reinicio = escopo.launch {
            val falta = estado.pausaAte - SystemClock.elapsedRealtime()
            delay(maxOf(esperaMinima, falta))
            if (!estado.ligado) return@launch
            runCatching { reconhecedor?.cancel(); reconhecedor?.startListening(intent) }
                .onFailure { ouvirDeNovo(1_000) }
        }
    }

    /** Uma sessão que acompanha o microfone aberto. O que foi dito entre as duas está na fila. */
    fun sessaoContinua(espera: Long) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        reinicio?.cancel()
        reinicio = escopo.launch {
            delay(espera)
            val e = escuta ?: return@launch
            if (!estado.ligado) return@launch
            sessaoDesde = SystemClock.elapsedRealtime()
            runCatching { reconhecedor?.cancel(); reconhecedor?.startListening(e.novaSessao(intent)) }
                .onFailure { sessaoContinua(1_000) }
        }
    }

    fun seguirDoJeitoComum() {
        pararEscuta()
        errosSeguidos = 0
        if (estado.ligado) ouvirDeNovo(300)
    }

    /** A sessão contínua acabou (sozinha ou por erro): começa outra, ou desiste se nem dura. */
    fun sessaoAcabou() {
        val curta = SystemClock.elapsedRealtime() - sessaoDesde < SESSAO_CURTA_MS
        errosSeguidos = if (curta) errosSeguidos + 1 else 0
        if (errosSeguidos >= 3) {
            ModoEscuta.recusado = true
            seguirDoJeitoComum()
        } else sessaoContinua(if (curta) 500 else 0)
    }

    fun ligarContinua(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !ModoEscuta.serve) return false
        val nova = EscutaContinua(
            pausaAte = { estado.pausaAte },
            aoFalhar = { recusou ->
                escopo.launch {
                    if (recusou) ModoEscuta.recusado = true
                    if (escuta != null) seguirDoJeitoComum()
                }
            }
        )
        if (!nova.iniciar()) return false
        escuta = nova
        estado.continua = true
        estado.ouvindo = true
        sessaoContinua(0)
        return true
    }

    DisposableEffect(reconhecedor) {
        reconhecedor?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { estado.ouvindo = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { if (escuta == null) estado.ouvindo = false }
            override fun onSegmentResults(segmentResults: Bundle) {
                errosSeguidos = 0
                val textos = segmentResults.textos()
                if (estado.ligado && textos.isNotEmpty()) aoTexto(textos)
            }
            override fun onEndOfSegmentedSession() { if (estado.ligado && escuta != null) sessaoAcabou() }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) {
                if (escuta == null) estado.ouvindo = false
                if (!estado.ligado) return
                if (escuta != null && error !in ERROS_QUE_DESLIGAM) {
                    sessaoAcabou()
                    return
                }
                when (error) {
                    // silêncio ou barulho sem fala: só volta a ouvir, sem som
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        errosSeguidos = 0
                        ouvirDeNovo(250)
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        parar("Sem permissão do microfone. Libere nas configurações do Android.")
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_SERVER, ERRO_IDIOMA, ERRO_IDIOMA_INDISPONIVEL ->
                        parar(
                            "Microfone desligado: sem internet e sem o português offline. " +
                                    "Na sede, baixe: Configurações > Google > Voz > Reconhecimento offline > Português."
                        )
                    else -> {
                        // ocupado, áudio, muitos pedidos, serviço caiu: tenta de novo, mas não para sempre
                        errosSeguidos++
                        if (errosSeguidos >= MAXIMO_ERROS_SEGUIDOS) {
                            parar("Microfone desligado: o reconhecimento de voz falhou várias vezes (erro $error). Toque para ligar de novo.")
                        } else {
                            ouvirDeNovo(if (error == ERRO_MUITOS_PEDIDOS || error == ERRO_SERVIDOR_CAIU) 2_000 else 800)
                        }
                    }
                }
            }
            override fun onResults(results: Bundle?) {
                val textos = results.textos()
                if (escuta != null) {
                    if (estado.ligado && textos.isNotEmpty()) aoTexto(textos)
                    if (estado.ligado) sessaoAcabou()
                    return
                }
                estado.ouvindo = false
                errosSeguidos = 0
                if (textos.isNotEmpty()) aoTexto(textos)
                if (estado.ligado) ouvirDeNovo(300)
            }
        })
        onDispose {
            reinicio?.cancel()
            pararEscuta()
            view.keepScreenOn = false
            runCatching { reconhecedor?.destroy() }
        }
    }

    // fora da tela (app em segundo plano, tela apagou) o Android não deixa ouvir: desliga
    val ciclo = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(ciclo) {
        val observador = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_STOP && estado.ligado) parar(null)
        }
        ciclo.addObserver(observador)
        onDispose { ciclo.removeObserver(observador) }
    }

    fun ligar() {
        if (reconhecedor == null) {
            estado.erro = "Este celular não tem reconhecimento de voz."
            return
        }
        estado.erro = null
        errosSeguidos = 0
        estado.ligado = true
        // a tela não apaga enquanto o microfone estiver ligado (o peão longe do celular)
        view.keepScreenOn = true
        if (!ligarContinua()) ouvirDeNovo(0)
    }

    val pedirPermissao = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) ligar() else estado.erro = "Sem permissão do microfone. Dá para liberar nas configurações do Android."
    }
    estado.aoLigar = {
        if (temMicrofone(contexto)) ligar() else pedirPermissao.launch(Manifest.permission.RECORD_AUDIO)
    }
    estado.aoDesligar = { parar(null) }
    return estado
}

private val ERROS_QUE_DESLIGAM = setOf(
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER, ERRO_IDIOMA, ERRO_IDIOMA_INDISPONIVEL
)

private fun Bundle?.textos(): List<String> =
    this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }

private fun temMicrofone(c: Context): Boolean =
    ContextCompat.checkSelfPermission(c, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Botão do microfone: verde "Falar" desligado; amarelo "Ouvindo" ligado (toque de novo desliga). */
@Composable
fun BotaoVoz(microfone: MicrofoneVoz, modifier: Modifier = Modifier) {
    val ligado = microfone.ligado
    // tirado em Configurações; se o microfone estiver ligado, fica para poder desligar
    if (!br.com.alura.gestbov.ui.theme.Aparencia.botaoVoz && !ligado) return
    ExtendedFloatingActionButton(
        onClick = { microfone.alternar() },
        modifier = modifier.semantics {
            contentDescription = if (ligado) "Microfone ligado. Toque para desligar" else "Ligar o microfone"
        },
        containerColor = if (ligado) WarningBg else CorAcao,
        contentColor = if (ligado) WarningText else CorSobreAcao,
        icon = { Icon(if (ligado) Icons.Outlined.Mic else Icons.Outlined.MicOff, contentDescription = null, modifier = Modifier.size(30.dp)) },
        text = {
            Text(
                when {
                    !ligado -> "Falar"
                    microfone.ouvindo -> "Ouvindo…"
                    else -> "Ligado"
                },
                style = MaterialTheme.typography.titleMedium
            )
        }
    )
}

/**
 * O mesmo microfone, para ficar ao lado do botão principal da barra de baixo (Pesagem e Manejo):
 * flutuando, ele cobria o "Digitar peso", a dose e o primeiro animal da lista.
 */
@Composable
fun BotaoVozNaBarra(microfone: MicrofoneVoz, modifier: Modifier = Modifier) {
    val ligado = microfone.ligado
    if (!br.com.alura.gestbov.ui.theme.Aparencia.botaoVoz && !ligado) return
    val cor = if (ligado) WarningText else br.com.alura.gestbov.ui.theme.AccentText
    val forma = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
    androidx.compose.foundation.layout.Column(
        modifier
            .widthIn(min = 76.dp)
            .heightIn(min = 56.dp)
            .clip(forma)
            .background(if (ligado) WarningBg else br.com.alura.gestbov.ui.theme.SageSurface)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) { microfone.alternar() }
            .semantics(mergeDescendants = true) {
                contentDescription = if (ligado) "Microfone ligado. Toque para desligar" else "Ligar o microfone"
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Icon(if (ligado) Icons.Outlined.Mic else Icons.Outlined.MicOff, contentDescription = null, tint = cor, modifier = Modifier.size(26.dp))
        Text(
            when {
                !ligado -> "Falar"
                microfone.ouvindo -> "Ouvindo"
                else -> "Ligado"
            },
            style = MaterialTheme.typography.labelMedium, color = cor, maxLines = 1
        )
    }
}
