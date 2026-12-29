package br.com.alura.gestbov.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.speech.RecognizerIntent
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import androidx.annotation.RequiresApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Se dá para ouvir sem parar neste celular (Android 13 e reconhecedor que aceite o áudio do app). */
object ModoEscuta {
    /** O reconhecedor não aceitou o áudio do app: usa o jeito comum até reabrir o app. */
    @Volatile
    var recusado = false
        internal set

    val serve: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !recusado
}

/**
 * Microfone aberto o tempo todo. No jeito comum, o Android fecha o microfone a cada frase e o app
 * liga de novo: o que é dito nesse meio se perde. Aqui quem grava é o app, sem parar, e o
 * reconhecimento recebe o som por um cano; se ele precisar recomeçar, o som espera na fila.
 *
 * O som vai como veio do microfone, sem tratamento: o reconhecedor do Google já lida bem com o
 * barulho, e limpar antes piorou o resultado (medido em dez/2026: 75 x 64 acertos em 110).
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class EscutaContinua(
    /** Até quando ignorar o microfone (o app está falando ou apitando). */
    private val pausaAte: () -> Long,
    /** Chamado na thread da gravação: o microfone caiu ou ninguém lê o som. */
    private val aoFalhar: (recusou: Boolean) -> Unit
) {
    private val trava = Any()
    private val fila = ArrayDeque<ByteBuffer>()
    private var saida: ParcelFileDescriptor? = null
    private var leitura: ParcelFileDescriptor? = null
    private var ultimoAvanco = 0L

    @Volatile
    private var rodando = false

    /** false = não deu para abrir o microfone. Só chamar com a permissão dada. */
    @SuppressLint("MissingPermission")
    fun iniciar(): Boolean {
        val minimo = AudioRecord.getMinBufferSize(TAXA, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minimo <= 0) return false
        val gravador = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION, TAXA, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, maxOf(minimo, TAXA * 2) // um segundo de folga
            )
        }.getOrNull() ?: return false
        if (gravador.state != AudioRecord.STATE_INITIALIZED || runCatching { gravador.startRecording() }.isFailure) {
            gravador.release()
            return false
        }
        rodando = true
        Thread({ gravar(gravador) }, "escuta-continua").start()
        return true
    }

    /** O pedido de reconhecimento que passa a ler deste microfone. O anterior é encerrado. */
    fun novaSessao(base: Intent): Intent = synchronized(trava) {
        fecharCano()
        val cano = ParcelFileDescriptor.createPipe()
        // sem travar: se ninguém ler, a gravação não pode parar
        Os.fcntlInt(cano[1].fileDescriptor, OsConstants.F_SETFL, OsConstants.O_NONBLOCK)
        leitura = cano[0]
        saida = cano[1]
        ultimoAvanco = SystemClock.elapsedRealtime()
        Intent(base)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, cano[0])
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, TAXA)
            // uma sessão só, com um resultado por frase, até o cano fechar
            .putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
            // com o áudio vindo do app, há resposta que só aparece no parcial
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    }

    fun parar() {
        rodando = false
        synchronized(trava) { fecharCano(); fila.clear() }
    }

    private fun fecharCano() {
        runCatching { saida?.close() }
        runCatching { leitura?.close() }
        saida = null
        leitura = null
    }

    private fun gravar(gravador: AudioRecord) {
        val passo = ShortArray(TAXA / 10)
        try {
            while (rodando) {
                var lidos = 0
                while (rodando && lidos < passo.size) {
                    val n = gravador.read(passo, lidos, passo.size - lidos)
                    if (n < 0) {
                        if (rodando) aoFalhar(false)
                        return
                    }
                    lidos += n
                }
                if (!rodando) return
                if (SystemClock.elapsedRealtime() < pausaAte()) passo.fill(0)
                val b = ByteBuffer.allocate(passo.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                passo.forEach { b.putShort(it) }
                b.rewind()
                if (!entregar(b)) {
                    aoFalhar(true)
                    return
                }
            }
        } finally {
            rodando = false
            runCatching { gravador.stop() }
            gravador.release()
        }
    }

    /** false = há muito tempo ninguém lê o som. */
    private fun entregar(novo: ByteBuffer): Boolean = synchronized(trava) {
        fila.addLast(novo)
        while (fila.size > MAXIMO_NA_FILA) fila.removeFirst()
        val cano = saida ?: return true // entre uma sessão e outra: espera na fila
        try {
            while (fila.isNotEmpty()) {
                val b = fila.first()
                if (Os.write(cano.fileDescriptor, b) > 0) ultimoAvanco = SystemClock.elapsedRealtime()
                if (b.hasRemaining()) break
                fila.removeFirst()
            }
        } catch (e: ErrnoException) {
            // EAGAIN: cano cheio, tenta no próximo passo. Outro erro: a sessão acabou, espera a próxima
            if (e.errno != OsConstants.EAGAIN) {
                fecharCano()
                return true
            }
        }
        SystemClock.elapsedRealtime() - ultimoAvanco < SEM_LEITURA_MS
    }

    private companion object {
        const val TAXA = 16_000
        /** 10 s em passos de 100 ms. */
        const val MAXIMO_NA_FILA = 100
        const val SEM_LEITURA_MS = 8_000L
    }
}
