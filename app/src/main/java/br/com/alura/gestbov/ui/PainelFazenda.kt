package br.com.alura.gestbov.ui

import android.content.Context
import android.util.Log
import br.com.alura.gestbov.api.AnimalContasDto
import br.com.alura.gestbov.api.GestBovApi
import br.com.alura.gestbov.api.PainelDto
import br.com.alura.gestbov.api.mensagemDaApi
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class PeriodoPainel(val codigo: String, val rotulo: String) {
    MES("30d", "30 dias"),
    TRIMESTRE("90d", "90 dias"),
    SEMESTRE("6m", "6 meses"),
    ANO("1a", "1 ano"),
    SAFRA("safra", "Safra")
}

data class EstadoPainel(
    val fazendaId: String? = null,
    val periodo: PeriodoPainel = PeriodoPainel.SEMESTRE,
    /** null = ainda não veio (nem da base, nem do celular). */
    val painel: PainelDto? = null,
    val animais: List<AnimalContasDto>? = null,
    /** Quando os dados vieram da base (millis). */
    val em: Long? = null,
    val carregando: Boolean = false,
    val erro: String? = null,
    /** Preço da @ digitado neste celular, no lugar do cadastrado na fazenda. */
    val precoDigitado: Double? = null
) {
    val precoArroba: Double? get() = precoDigitado ?: painel?.precoArroba?.takeIf { it > 0 }
    val kgArroba: Double get() = painel?.kgArroba?.takeIf { it > 0 } ?: KG_ARROBA_PADRAO

    /** false = o cargo não vê R$ (a base manda os valores vazios). */
    val veValores: Boolean get() = painel?.financeiroVisivel != false
}

/**
 * Dados do painel e das contas do lote: GET /dashboard e GET /animais com todos os status (o
 * vendido e o morto também contam, e não ficam no rebanho do celular). A última resposta é
 * guardada para abrir sem internet, e apagada ao sair da conta.
 */
class PainelFazenda(
    contexto: Context,
    private val api: GestBovApi,
    private val scope: CoroutineScope,
    private val fazendaAtual: () -> String?
) {
    private class Guardado(
        val periodo: String? = null,
        val painel: PainelDto? = null,
        val animais: List<AnimalContasDto>? = null,
        val em: Long = 0L
    )

    // fora do backup do Android: tem valores em R$ da fazenda
    private val pasta: File = contexto.noBackupFilesDir
    private val prefs = contexto.getSharedPreferences("gestbov_painel", Context.MODE_PRIVATE)
    private val gson = Gson()
    private var job: Job? = null

    private val _estado = MutableStateFlow(EstadoPainel())
    val estado: StateFlow<EstadoPainel> = _estado.asStateFlow()

    private fun arquivo(fazendaId: String) =
        File(pasta, "painel_${fazendaId.filter { it.isLetterOrDigit() || it == '-' }}.json")

    /** Ao abrir a tela: mostra o guardado e busca na base, se o que há tem mais de 2 minutos. */
    fun abrir() {
        val fazendaId = fazendaAtual() ?: return
        val atual = _estado.value
        if (atual.fazendaId == fazendaId) {
            val fresco = atual.em != null && System.currentTimeMillis() - atual.em < FRESCO_MS
            if (!fresco && !atual.carregando) buscar(fazendaId, atual.periodo)
            return
        }
        _estado.value = EstadoPainel(
            fazendaId = fazendaId,
            carregando = true,
            precoDigitado = prefs.getFloat(fazendaId, 0f).takeIf { it > 0f }?.toDouble()
        )
        buscar(fazendaId, _estado.value.periodo, lerGuardado = true)
    }

    fun atualizar() {
        buscar(fazendaAtual() ?: return, _estado.value.periodo)
    }

    fun mudarPeriodo(periodo: PeriodoPainel) {
        val fazendaId = fazendaAtual() ?: return
        if (periodo == _estado.value.periodo) return
        _estado.update { it.copy(periodo = periodo) }
        buscar(fazendaId, periodo, soPainel = true)
    }

    /** null = volta a usar o preço cadastrado na fazenda. */
    fun definirPreco(preco: Double?) {
        val fazendaId = fazendaAtual() ?: return
        prefs.edit().apply {
            if (preco == null) remove(fazendaId) else putFloat(fazendaId, preco.toFloat())
        }.apply()
        _estado.update { it.copy(precoDigitado = preco) }
    }

    fun apagar(fazendaId: String) {
        job?.cancel()
        _estado.value = EstadoPainel()
        prefs.edit().remove(fazendaId).apply()
        runCatching { arquivo(fazendaId).delete() }
    }

    /** [soPainel]: trocou o período; os animais que já estão na tela continuam valendo. */
    private fun buscar(
        fazendaId: String,
        periodo: PeriodoPainel,
        lerGuardado: Boolean = false,
        soPainel: Boolean = false
    ) {
        job?.cancel()
        _estado.update { it.copy(carregando = true, erro = null) }
        job = scope.launch {
            if (lerGuardado) {
                val g = withContext(Dispatchers.IO) {
                    runCatching {
                        arquivo(fazendaId).takeIf { it.exists() }
                            ?.let { gson.fromJson(it.readText(), Guardado::class.java) }
                    }.getOrNull()
                }
                if (g != null) _estado.update {
                    it.copy(painel = g.painel, animais = g.animais, em = g.em)
                }
            }
            try {
                val painel = api.painel(periodo.codigo)
                val naTela = _estado.value.takeIf { soPainel && it.animais != null && it.em != null }
                val animais = naTela?.animais ?: todosAnimais()
                if (fazendaAtual() != fazendaId) return@launch
                val agora = naTela?.em ?: System.currentTimeMillis()
                _estado.update {
                    it.copy(painel = painel, animais = animais, em = agora, carregando = false, erro = null)
                }
                withContext(Dispatchers.IO) {
                    runCatching {
                        arquivo(fazendaId).writeText(
                            gson.toJson(Guardado(periodo.codigo, painel, animais, agora))
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("PainelFazenda", "Painel falhou: ${e.mensagemDaApi() ?: e}")
                _estado.update {
                    it.copy(
                        carregando = false,
                        erro = e.mensagemDaApi() ?: "Não deu para buscar na base. Confira a internet."
                    )
                }
            }
        }
    }

    private suspend fun todosAnimais(): List<AnimalContasDto> {
        val todos = mutableListOf<AnimalContasDto>()
        var pagina = 1
        while (pagina <= MAX_PAGINAS) {
            val r = api.animaisParaContas(pagina, POR_PAGINA)
            val itens = r.items.orEmpty()
            todos += itens
            if (itens.isEmpty() || todos.size >= (r.total ?: Int.MAX_VALUE)) break
            pagina++
        }
        return todos.distinctBy { it.id ?: it }
    }

    private companion object {
        const val FRESCO_MS = 2 * 60 * 1000L
        const val POR_PAGINA = 500
        const val MAX_PAGINAS = 60
    }
}
