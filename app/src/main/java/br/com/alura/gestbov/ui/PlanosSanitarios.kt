package br.com.alura.gestbov.ui

import android.content.Context
import android.util.Log
import br.com.alura.gestbov.api.GestBovApi
import br.com.alura.gestbov.api.PlanoResumo
import br.com.alura.gestbov.api.paraPlanos
import com.google.gson.Gson
import com.google.gson.JsonElement
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.File

/** Os planos da fazenda. [disponivel] = false: a base ainda não tem a função, as telas escondem tudo. */
data class EstadoPlanos(
    val fazendaId: String? = null,
    val disponivel: Boolean = false,
    val planos: List<PlanoResumo> = emptyList()
)

/** A lista de planos, guardada no celular para cadastrar sem internet. */
class PlanosSanitarios(
    contexto: Context,
    private val api: GestBovApi,
    private val escopo: CoroutineScope,
    private val fazendaAtual: () -> String?
) {
    private val app = contexto.applicationContext
    private val gson = Gson()

    private val _estado = MutableStateFlow(EstadoPlanos())
    val estado: StateFlow<EstadoPlanos> = _estado.asStateFlow()

    // ------------------------------------------------------------ arquivos

    private fun pasta(fazendaId: String) = File(File(app.filesDir, "planos_sanitarios"), fazendaId)
    private fun arquivoLista(fazendaId: String) = File(pasta(fazendaId), "lista.json")

    private suspend fun gravar(arquivo: File, texto: String) = withContext(Dispatchers.IO) {
        runCatching {
            arquivo.parentFile?.mkdirs()
            arquivo.writeText(texto)
        }.onFailure { Log.w(TAG, "Não consegui guardar ${arquivo.name}: $it") }
        Unit
    }

    private suspend fun ler(arquivo: File): String? = withContext(Dispatchers.IO) {
        runCatching { arquivo.takeIf { it.exists() }?.readText() }.getOrNull()
    }

    private fun lerJson(texto: String): JsonElement? =
        runCatching { gson.fromJson(texto, JsonElement::class.java) }.getOrNull()

    // ------------------------------------------------------------ lista de planos

    /** Mostra a lista guardada (se for a primeira vez nesta fazenda). */
    private suspend fun abrirGuardada(fazendaId: String) {
        if (_estado.value.fazendaId == fazendaId) return
        val planos = ler(arquivoLista(fazendaId))?.let(::lerJson)?.paraPlanos()
        if (fazendaAtual() == fazendaId && _estado.value.fazendaId != fazendaId) {
            _estado.value = EstadoPlanos(fazendaId, disponivel = planos != null, planos = planos.orEmpty())
        }
    }

    /** Traz os planos da base. 404 = a base ainda não tem planos: esconde a função. */
    fun atualizarLista() {
        val fazendaId = fazendaAtual() ?: return
        escopo.launch {
            abrirGuardada(fazendaId)
            try {
                val json = api.listarPlanosSanitarios()
                if (fazendaAtual() != fazendaId) return@launch
                _estado.value = EstadoPlanos(fazendaId, disponivel = true, planos = json.paraPlanos())
                gravar(arquivoLista(fazendaId), gson.toJson(json))
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (e.code() == 404 && fazendaAtual() == fazendaId) {
                    _estado.value = EstadoPlanos(fazendaId, disponivel = false)
                    withContext(Dispatchers.IO) { arquivoLista(fazendaId).delete() }
                } else {
                    Log.w(TAG, "GET /planos-sanitarios recusou (HTTP ${e.code()})")
                }
            } catch (e: Exception) {
                Log.w(TAG, "GET /planos-sanitarios falhou: $e") // sem internet: vale a guardada
            }
        }
    }

    /** Logout: some do celular o que é desta fazenda. */
    suspend fun apagar(fazendaId: String) {
        _estado.value = EstadoPlanos()
        withContext(Dispatchers.IO) { pasta(fazendaId).deleteRecursively() }
    }

    private companion object {
        const val TAG = "PlanosSanitarios"
    }
}
