package br.com.alura.gestbov.ui

import br.com.alura.gestbov.api.ItemSanitario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Os produtos do estoque que dá para aplicar (medicamento, vacina, vermífugo), guardados no celular.
 *
 * Quem pede recebe na hora o que está guardado, com ou sem internet, e recebe DE NOVO se a base
 * trouxer coisa nova. Só espera a rede quem nunca baixou a lista. Usar sempre na thread principal.
 */
class EstoqueDoCelular(
    private val escopo: CoroutineScope,
    private val fazendaAtual: () -> String?,
    private val online: () -> Boolean,
    private val buscar: suspend () -> List<ItemSanitario>,
    private val ler: (fazendaId: String) -> List<ItemSanitario>,
    private val salvar: (fazendaId: String, List<ItemSanitario>) -> Unit,
    private val agora: () -> Long = System::currentTimeMillis
) {
    private var itens: Map<String, ItemSanitario> = emptyMap()

    private val _desatualizado = MutableStateFlow(false)
    /** true = não deu para conferir na base: o saldo pode estar defasado. */
    val desatualizado: StateFlow<Boolean> = _desatualizado.asStateFlow()

    /** Quando veio da base (0 = nunca, ou o saldo mudou depois). */
    private var buscadoEm = 0L
    /** Sobe a cada baixa: uma busca que saiu antes dela traria o saldo velho. */
    private var versao = 0
    private var job: Job? = null
    private val esperando = mutableListOf<(Result<List<ItemSanitario>>) -> Unit>()

    operator fun get(itemId: String): ItemSanitario? {
        abrirGuardado()
        return itens[itemId]
    }

    private fun abrirGuardado() {
        if (itens.isEmpty()) fazendaAtual()?.let { itens = ler(it).associateBy { i -> i.id } }
    }

    private fun lista() = itens.values.sortedBy { it.nome.lowercase() }

    /** [forcar]: confere na base mesmo que tenha buscado há pouco. */
    fun carregar(forcar: Boolean = false, onResultado: (Result<List<ItemSanitario>>) -> Unit = {}) {
        abrirGuardado()
        if (itens.isNotEmpty()) {
            onResultado(Result.success(lista()))
            if (!forcar && !_desatualizado.value && agora() - buscadoEm < FRESCO_MS) return
            if (!online()) {
                _desatualizado.value = true
                return
            }
        }
        esperando += onResultado
        if (job?.isActive == true) return
        job = escopo.launch {
            val r = try {
                Result.success(baixar() ?: return@launch)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // quem já recebeu o guardado fica com ele
                if (itens.isNotEmpty()) {
                    _desatualizado.value = true
                    Result.success(lista())
                } else Result.failure(e)
            }
            val quem = esperando.toList()
            esperando.clear()
            quem.forEach { it(r) }
        }
    }

    /** null = saiu ou trocou de conta no meio. */
    private suspend fun baixar(): List<ItemSanitario>? {
        val fazendaId = fazendaAtual() ?: throw IllegalStateException("sem fazenda")
        var tentativas = 0
        while (true) {
            val antes = versao
            val nova = buscar()
            if (fazendaAtual() != fazendaId) return null
            if (versao != antes && ++tentativas < 3) continue // aplicou no meio: o saldo já é outro
            itens = nova.associateBy { it.id }
            salvar(fazendaId, nova)
            buscadoEm = if (versao == antes) agora() else 0L
            _desatualizado.value = false
            return lista()
        }
    }

    /** Aplicou: abate do saldo guardado, para a próxima aplicação já contar com isso. */
    fun descontar(itemId: String, dose: Double) {
        val fazendaId = fazendaAtual() ?: return
        abrirGuardado()
        val item = itens[itemId] ?: return
        val saldo = item.saldoAplicacao ?: return
        itens = itens + (itemId to item.copy(saldoAplicacao = saldo - dose)) // pode ficar negativo
        salvar(fazendaId, lista())
    }

    /** O saldo mudou na base: a próxima abertura confere de novo. */
    fun mudou() {
        versao++
        buscadoEm = 0L
    }

    /** Saiu ou trocou de conta. */
    fun limpar() {
        job?.cancel()
        job = null
        esperando.clear()
        itens = emptyMap()
        _desatualizado.value = false
        mudou()
    }

    private companion object {
        const val FRESCO_MS = 5 * 60_000L
    }
}
