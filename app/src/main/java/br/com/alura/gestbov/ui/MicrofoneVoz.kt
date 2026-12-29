package br.com.alura.gestbov.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
    internal var pausaAte = 0L

    fun alternar() = if (ligado) desligar() else aoLigar()
    fun desligar() = aoDesligar()

    /** Não ouvir por [ms] (enquanto o app fala ou apita, para não ouvir a si mesmo). */
    fun pausar(ms: Long) {
        pausaAte = maxOf(pausaAte, SystemClock.elapsedRealtime() + ms)
    }
}

private const val ERRO_MUITOS_PEDIDOS = 10   // SpeechRecognizer.ERROR_TOO_MANY_REQUESTS (API 31)
private const val ERRO_SERVIDOR_CAIU = 11    // ERROR_SERVER_DISCONNECTED (API 31)
private const val ERRO_IDIOMA = 12           // ERROR_LANGUAGE_NOT_SUPPORTED (API 31)
private const val ERRO_IDIOMA_INDISPONIVEL = 13 // ERROR_LANGUAGE_UNAVAILABLE (API 31)

/** Depois de tantos erros seguidos (que não são silêncio) o microfone desliga e avisa. */
private const val MAXIMO_ERROS_SEGUIDOS = 5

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
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            // frase com pausa no meio ("brinco 422 ... peso 350") não corta tão cedo
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_500L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_200L)
    }

    fun parar(motivo: String?) {
        reinicio?.cancel()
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

    DisposableEffect(reconhecedor) {
        reconhecedor?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { estado.ouvindo = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { estado.ouvindo = false }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) {
                estado.ouvindo = false
                if (!estado.ligado) return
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
                estado.ouvindo = false
                errosSeguidos = 0
                val textos = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                if (textos.isNotEmpty()) aoTexto(textos)
                if (estado.ligado) ouvirDeNovo(300)
            }
        })
        onDispose {
            reinicio?.cancel()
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
        ouvirDeNovo(0)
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
