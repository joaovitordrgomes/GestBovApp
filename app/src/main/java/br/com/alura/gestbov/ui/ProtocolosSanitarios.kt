package br.com.alura.gestbov.ui

import android.content.Context
import android.util.Log
import br.com.alura.gestbov.api.AcaoEtapa
import br.com.alura.gestbov.api.EncerrarProtocoloRequest
import br.com.alura.gestbov.api.GestBovApi
import br.com.alura.gestbov.api.PendenciaDaFazenda
import br.com.alura.gestbov.api.ProtocoloDoAnimal
import br.com.alura.gestbov.api.ProtocoloRemoto
import br.com.alura.gestbov.api.VincularProtocoloRequest
import br.com.alura.gestbov.api.avisosDoProtocolo
import br.com.alura.gestbov.api.codigoDaBase
import br.com.alura.gestbov.api.detalheOriginal
import br.com.alura.gestbov.api.garantirSucesso
import br.com.alura.gestbov.api.juntarPaginas
import br.com.alura.gestbov.api.paraPendencias
import br.com.alura.gestbov.api.paraProtocolos
import br.com.alura.gestbov.api.paraProtocolosDoAnimal
import br.com.alura.gestbov.api.proximoCursor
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
import java.util.UUID

/** As pendências da fazenda. [disponivel] = false: a base ainda não tem a lista e ela não aparece. */
data class EstadoPendencias(
    val fazendaId: String? = null,
    val disponivel: Boolean = false,
    val pendencias: List<PendenciaDaFazenda> = emptyList(),
    val carregando: Boolean = false,
    val erro: String? = null,
    /** Quando veio da base (ms). */
    val vistoEm: Long? = null
)

/** Os protocolos do animal que está aberto na ficha. */
data class EstadoProtocolosAnimal(
    val animalId: Long? = null,
    /** null = ainda não se sabe. */
    val protocolos: List<ProtocoloDoAnimal>? = null,
    val carregando: Boolean = false,
    val erro: String? = null,
    val vistoEm: Long? = null,
    /** A base ainda não tem esta rota: o cartão some da ficha. */
    val semFuncao: Boolean = false,
    /** Recados da base sobre o último registro (estoque negativo, etapa sem alerta...). */
    val avisos: List<String> = emptyList()
)

/**
 * Protocolos sanitários do lado do app. O que veio da base fica guardado no celular, para
 * consultar no curral sem internet. Registrar ainda precisa de internet: não há fila aqui.
 */
class ProtocolosSanitarios(
    contexto: Context,
    private val api: GestBovApi,
    private val escopo: CoroutineScope,
    /** Registrou aplicação: o estoque, o histórico e a carência do animal mudaram. */
    private val aoAplicar: (Animal) -> Unit,
    private val fazendaAtual: () -> String?
) {
    private val app = contexto.applicationContext
    private val gson = Gson()

    private val _fazenda = MutableStateFlow(EstadoPendencias())
    val fazenda: StateFlow<EstadoPendencias> = _fazenda.asStateFlow()
    private val _doAnimal = MutableStateFlow(EstadoProtocolosAnimal())
    val doAnimal: StateFlow<EstadoProtocolosAnimal> = _doAnimal.asStateFlow()
    private var jobFazenda: Job? = null
    private var jobAnimal: Job? = null
    private var buscadoEm = 0L

    // ------------------------------------------------------------ guardado no celular

    private class Guardado(val vistoEm: Long = 0L, val json: String = "")

    private fun pasta(fazendaId: String) = File(File(app.filesDir, "protocolos_sanitarios"), fazendaId)
    private fun arquivoFazenda(fazendaId: String) = File(pasta(fazendaId), "pendencias.json")
    private fun arquivoAnimal(fazendaId: String, remotoId: String) = File(pasta(fazendaId), "animal_$remotoId.json")

    private suspend fun gravar(arquivo: File, json: JsonElement, vistoEm: Long) = withContext(Dispatchers.IO) {
        runCatching {
            arquivo.parentFile?.mkdirs()
            arquivo.writeText(gson.toJson(Guardado(vistoEm, gson.toJson(json))))
        }.onFailure { Log.w(TAG, "Não consegui guardar ${arquivo.name}: $it") }
        Unit
    }

    private suspend fun ler(arquivo: File): Pair<Long, JsonElement>? = withContext(Dispatchers.IO) {
        runCatching {
            if (!arquivo.exists()) return@runCatching null
            val g = gson.fromJson(arquivo.readText(), Guardado::class.java)
            g.vistoEm to gson.fromJson(g.json, JsonElement::class.java)
        }.getOrNull()
    }

    // ------------------------------------------------------------ pendências da fazenda

    /** Mostra o guardado e busca na base. Sem [forcar], pula se buscou há pouco. */
    fun atualizar(forcar: Boolean = false) {
        val fazendaId = fazendaAtual() ?: return
        val agora = System.currentTimeMillis()
        val espera = if (_fazenda.value.disponivel) ESPERA_MS else ESPERA_SEM_FUNCAO_MS
        if (!forcar && _fazenda.value.fazendaId == fazendaId && agora - buscadoEm < espera) return
        buscadoEm = agora
        jobFazenda?.cancel()
        jobFazenda = escopo.launch {
            if (_fazenda.value.fazendaId != fazendaId) {
                val g = ler(arquivoFazenda(fazendaId))
                _fazenda.value = EstadoPendencias(
                    fazendaId, disponivel = g != null,
                    pendencias = g?.second?.paraPendencias().orEmpty(), vistoEm = g?.first
                )
            }
            _fazenda.value = _fazenda.value.copy(carregando = true, erro = null)
            try {
                val json = buscarPendencias()
                if (fazendaAtual() != fazendaId) return@launch
                val visto = System.currentTimeMillis()
                _fazenda.value = EstadoPendencias(fazendaId, true, json.paraPendencias(), vistoEm = visto)
                gravar(arquivoFazenda(fazendaId), json, visto)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (e.rotaNaoExiste()) {
                    _fazenda.value = EstadoPendencias(fazendaId)
                    withContext(Dispatchers.IO) { arquivoFazenda(fazendaId).delete() }
                } else {
                    _fazenda.value = _fazenda.value.copy(carregando = false, erro = e.detalheOriginal())
                }
            } catch (e: Exception) {
                Log.w(TAG, "GET pendências falhou: $e")
                _fazenda.value = _fazenda.value.copy(carregando = false, erro = "Sem internet: não deu para atualizar.")
            }
        }
    }

    /** Todas as páginas. Traz também o que vence nos próximos dias, para a lista envelhecer certa sem internet. */
    private suspend fun buscarPendencias(): JsonElement {
        val paginas = mutableListOf<JsonElement>()
        var cursor: String? = null
        do {
            val pagina = api.pendenciasDaFazenda(DIAS_A_FRENTE, POR_PAGINA, cursor)
            paginas += pagina
            cursor = pagina.proximoCursor()
        } while (cursor != null && paginas.size < MAX_PAGINAS)
        return paginas.juntarPaginas()
    }

    // ------------------------------------------------------------ protocolos do animal

    fun carregar(animal: Animal) {
        jobAnimal?.cancel()
        val fazendaId = fazendaAtual() ?: return
        val naTela = _doAnimal.value.takeIf { it.animalId == animal.id }
        _doAnimal.value = (naTela ?: EstadoProtocolosAnimal(animal.id)).copy(erro = null)
        val remotoId = animal.remotoId ?: return
        jobAnimal = escopo.launch {
            _doAnimal.value = _doAnimal.value.copy(carregando = true)
            if (_doAnimal.value.protocolos == null) ler(arquivoAnimal(fazendaId, remotoId))?.let { (visto, json) ->
                _doAnimal.value = _doAnimal.value.copy(protocolos = json.paraProtocolosDoAnimal(), vistoEm = visto)
            }
            try {
                val json = api.protocolosDoAnimal(remotoId)
                val visto = System.currentTimeMillis()
                _doAnimal.value = EstadoProtocolosAnimal(
                    animal.id, json.paraProtocolosDoAnimal(), vistoEm = visto, avisos = _doAnimal.value.avisos
                )
                gravar(arquivoAnimal(fazendaId, remotoId), json, visto)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "GET protocolos do animal falhou: $e")
                if (e is HttpException && e.rotaNaoExiste()) {
                    _doAnimal.value = EstadoProtocolosAnimal(animal.id, semFuncao = true)
                    return@launch
                }
                _doAnimal.value = _doAnimal.value.copy(
                    carregando = false,
                    erro = if (e is HttpException) e.detalheOriginal() else "Sem internet: não deu para atualizar."
                )
            }
        }
    }

    // ------------------------------------------------------------ mudanças (precisam de internet)

    /** [onResultado]: null = deu certo; senão, o motivo. */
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
        fun recarregar() {
            if (_doAnimal.value.animalId == animal.id) carregar(animal)
            atualizar(forcar = true)
        }
        escopo.launch {
            if (_doAnimal.value.animalId == animal.id) _doAnimal.value = _doAnimal.value.copy(avisos = emptyList())
            try {
                val avisos = chamada(remotoId).garantirSucesso().body()?.avisosDoProtocolo().orEmpty()
                if (_doAnimal.value.animalId == animal.id) _doAnimal.value = _doAnimal.value.copy(avisos = avisos)
                onResultado(null)
                recarregar()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                onResultado(
                    // a resposta se perdeu, a pessoa mudou algo e mandou de novo: o primeiro valeu
                    if (e.codigoDaBase() == "chave_reutilizada") "O registro anterior já tinha entrado. Volte e confira a etapa."
                    else e.detalheOriginal()
                )
                // 404 e 409: alguém mexeu antes; a ficha estava velha
                if (e.code() == 404 || e.code() == 409) recarregar()
            } catch (_: Exception) {
                onResultado("Sem conexão com a base. Tente de novo: se já tinha entrado, não repete.")
                recarregar()
            }
        }
    }

    /** Os protocolos da fazenda, para pôr um animal em outro. */
    fun listar(onResultado: (Result<List<ProtocoloRemoto>>) -> Unit) {
        escopo.launch {
            onResultado(
                try {
                    Result.success(api.listarProtocolos().paraProtocolos())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            )
        }
    }

    fun vincular(animal: Animal, protocoloId: String, onResultado: (String?) -> Unit) =
        mudar(animal, onResultado) {
            api.vincularProtocolo(protocoloId, VincularProtocoloRequest(listOf(it)))
        }

    fun encerrar(animal: Animal, vinculoId: String, motivo: String, onResultado: (String?) -> Unit) =
        mudar(animal, onResultado) { api.encerrarProtocolo(vinculoId, EncerrarProtocoloRequest(motivo)) }

    /** [chave]: a mesma enquanto a janela estiver aberta, para tentar de novo sem aplicar duas vezes. */
    fun registrar(
        animal: Animal, vinculoId: String, etapaId: String, acao: AcaoEtapa, chave: String, onResultado: (String?) -> Unit
    ) = mudar(animal, { motivo ->
        onResultado(motivo)
        if (motivo == null && acao is AcaoEtapa.Realizar) aoAplicar(animal)
    }) {
        when (acao) {
            is AcaoEtapa.Realizar -> api.realizarEtapa(vinculoId, etapaId, acao, chave)
            is AcaoEtapa.Adiar -> api.adiarEtapa(vinculoId, etapaId, acao, chave)
            is AcaoEtapa.Pular -> api.pularEtapa(vinculoId, etapaId, acao, chave)
        }
    }

    fun novaChave(): String = UUID.randomUUID().toString()

    /** Logout: some do celular o que é desta fazenda. */
    suspend fun apagar(fazendaId: String) {
        jobFazenda?.cancel()
        jobAnimal?.cancel()
        buscadoEm = 0L
        _fazenda.value = EstadoPendencias()
        _doAnimal.value = EstadoProtocolosAnimal()
        withContext(Dispatchers.IO) { pasta(fazendaId).deleteRecursively() }
    }

    private companion object {
        const val TAG = "ProtocolosSanitarios"
        const val ESPERA_MS = 2 * 60_000L
        const val ESPERA_SEM_FUNCAO_MS = 30 * 60_000L
        // os máximos que a base aceita
        const val DIAS_A_FRENTE = 30
        const val POR_PAGINA = 200
        // só para nunca ficar preso: 20 mil animais dão umas 113
        const val MAX_PAGINAS = 500

        /** 404 da rota em si, e não de um animal ou vínculo que sumiu. */
        fun HttpException.rotaNaoExiste(): Boolean =
            code() == 405 || (code() == 404 && codigoDaBase() != "nao_encontrado")
    }
}
