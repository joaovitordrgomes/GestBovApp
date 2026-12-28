package br.com.alura.gestbov.ui

import android.content.Context
import android.util.Log
import br.com.alura.gestbov.api.AjustarEtapaRequest
import br.com.alura.gestbov.api.ConcluirEtapaRequest
import br.com.alura.gestbov.api.EscolherPlanoRequest
import br.com.alura.gestbov.api.EtapaAgenda
import br.com.alura.gestbov.api.GestBovApi
import br.com.alura.gestbov.api.PlanoDoAnimal
import br.com.alura.gestbov.api.PlanoResumo
import br.com.alura.gestbov.api.TratamentoRequest
import br.com.alura.gestbov.api.detalheOriginal
import br.com.alura.gestbov.api.garantirSucesso
import br.com.alura.gestbov.api.paraDataApi
import br.com.alura.gestbov.api.paraPlanoDoAnimal
import br.com.alura.gestbov.api.paraPlanos
import br.com.alura.gestbov.data.Animal
import com.google.gson.Gson
import com.google.gson.JsonElement
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response
import java.io.File

/** Os planos da fazenda. [disponivel] = false: a base ainda não tem a função, as telas escondem tudo. */
data class EstadoPlanos(
    val fazendaId: String? = null,
    val disponivel: Boolean = false,
    val planos: List<PlanoResumo> = emptyList()
)

/** O calendário do animal que está aberto na ficha. */
data class EstadoPlanoAnimal(
    val animalId: Long? = null,
    val plano: PlanoDoAnimal? = null,
    val carregando: Boolean = false,
    val erro: String? = null,
    /** Quando veio da base (ms). */
    val vistoEm: Long? = null
)

/**
 * Plano sanitário do lado do app: a lista de planos (guardada no celular, para cadastrar sem
 * internet) e o calendário de cada animal aberto (guardado também, só para consultar).
 *
 * Escolher plano, ajustar etapa e incluir tratamento precisam de internet, como o
 * "Aplicar medicamento" da ficha: quem calcula as datas é a base.
 */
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

    private val _doAnimal = MutableStateFlow(EstadoPlanoAnimal())
    val doAnimal: StateFlow<EstadoPlanoAnimal> = _doAnimal.asStateFlow()
    private var jobAnimal: Job? = null

    /** O que fica gravado do calendário de um animal. */
    private class PlanoGuardado(val vistoEm: Long = 0L, val json: String = "")

    // ------------------------------------------------------------ arquivos

    private fun pasta(fazendaId: String) = File(File(app.filesDir, "planos_sanitarios"), fazendaId)
    private fun arquivoLista(fazendaId: String) = File(pasta(fazendaId), "lista.json")
    private fun arquivoAnimal(fazendaId: String, remotoId: String) = File(pasta(fazendaId), "animal_$remotoId.json")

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

    // ------------------------------------------------------------ calendário do animal

    /** Mostra na hora o que ficou guardado e depois busca na base. */
    fun carregar(animal: Animal) {
        jobAnimal?.cancel()
        val fazendaId = fazendaAtual() ?: return
        val remotoId = animal.remotoId
        val naTela = _doAnimal.value.takeIf { it.animalId == animal.id }
        _doAnimal.value = (naTela ?: EstadoPlanoAnimal(animalId = animal.id)).copy(erro = null)
        jobAnimal = escopo.launch {
            abrirGuardada(fazendaId)
            if (remotoId == null || !_estado.value.disponivel) return@launch
            _doAnimal.value = _doAnimal.value.copy(carregando = true)
            if (_doAnimal.value.plano == null) {
                ler(arquivoAnimal(fazendaId, remotoId))
                    ?.let { texto -> runCatching { gson.fromJson(texto, PlanoGuardado::class.java) }.getOrNull() }
                    ?.let { g ->
                        val plano = lerJson(g.json)?.paraPlanoDoAnimal() ?: return@let
                        _doAnimal.value = _doAnimal.value.copy(plano = plano, vistoEm = g.vistoEm)
                    }
            }
            try {
                val json = api.planoDoAnimal(remotoId)
                val agora = System.currentTimeMillis()
                _doAnimal.value = EstadoPlanoAnimal(animal.id, json.paraPlanoDoAnimal(), vistoEm = agora)
                gravar(arquivoAnimal(fazendaId, remotoId), gson.toJson(PlanoGuardado(agora, gson.toJson(json))))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "GET plano do animal falhou: $e")
                _doAnimal.value = _doAnimal.value.copy(
                    carregando = false,
                    erro = if (e is HttpException) e.detalheOriginal()
                    else "Sem internet: não deu para atualizar o plano."
                )
            }
        }
    }

    // ------------------------------------------------------------ mudanças (precisam de internet)

    /** [onResultado]: null = deu certo; senão, o motivo. Recarrega o calendário no fim. */
    private fun mudar(
        animal: Animal,
        onResultado: (String?) -> Unit,
        chamada: suspend (remotoId: String) -> Response<JsonElement>
    ) {
        val remotoId = animal.remotoId
        if (remotoId == null) {
            onResultado("Este animal ainda não subiu para a base. Sincronize com internet antes.")
            return
        }
        escopo.launch {
            try {
                chamada(remotoId).garantirSucesso()
                onResultado(null)
                if (_doAnimal.value.animalId == animal.id) carregar(animal)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                onResultado(e.detalheOriginal())
            } catch (_: Exception) {
                onResultado("Sem conexão com a base. Confira se a mudança entrou antes de tentar de novo.")
                if (_doAnimal.value.animalId == animal.id) carregar(animal)
            }
        }
    }

    /**
     * Põe o animal no plano. Quem já tem um: [substituir] = false faz a base recusar, e
     * [onResultado] recebe a recusa; a tela pergunta antes e chama com true.
     */
    fun escolher(animal: Animal, planoId: String, substituir: Boolean, onResultado: (String?) -> Unit) =
        mudar(animal, onResultado) { api.escolherPlanoDoAnimal(it, EscolherPlanoRequest(planoId, substituir)) }

    fun tirar(animal: Animal, onResultado: (String?) -> Unit) =
        mudar(animal, onResultado) { api.tirarPlanoDoAnimal(it) }

    fun ajustar(animal: Animal, etapa: EtapaAgenda, ajuste: AjustarEtapaRequest, onResultado: (String?) -> Unit) =
        mudar(animal, onResultado) { api.ajustarEtapa(it, etapa.id, ajuste) }

    fun incluirTratamento(animal: Animal, tratamento: TratamentoRequest, onResultado: (String?) -> Unit) =
        mudar(animal, onResultado) { api.incluirTratamento(it, tratamento) }

    /** A chave é uma por toque: o reenvio automático da rede não conta a tarefa duas vezes. */
    fun concluir(animal: Animal, etapa: EtapaAgenda, onResultado: (String?) -> Unit) {
        val chave = java.util.UUID.randomUUID().toString()
        mudar(animal, onResultado) {
            api.concluirEtapa(it, etapa.id, ConcluirEtapaRequest(System.currentTimeMillis().paraDataApi()), chave)
        }
    }

    /** Logout: some do celular o que é desta fazenda. */
    suspend fun apagar(fazendaId: String) {
        jobAnimal?.cancel()
        _estado.value = EstadoPlanos()
        _doAnimal.value = EstadoPlanoAnimal()
        withContext(Dispatchers.IO) { pasta(fazendaId).deleteRecursively() }
    }

    private companion object {
        const val TAG = "PlanosSanitarios"
    }
}
