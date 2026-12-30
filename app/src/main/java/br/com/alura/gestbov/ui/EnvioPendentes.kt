package br.com.alura.gestbov.ui

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.ConnectivityManager
import br.com.alura.gestbov.data.AplicacaoPendente
import br.com.alura.gestbov.data.ConferidorPesagem
import br.com.alura.gestbov.data.FilaAplicacoes
import br.com.alura.gestbov.data.FilaPesagens
import br.com.alura.gestbov.data.AnotacaoCampo
import br.com.alura.gestbov.data.chaveNoHistorico
import br.com.alura.gestbov.data.comoEvento
import br.com.alura.gestbov.data.EnviadorAnotacao
import br.com.alura.gestbov.data.EscopoAnotacao
import br.com.alura.gestbov.data.FilaAnotacoes
import br.com.alura.gestbov.data.RegrasAnotacao
import br.com.alura.gestbov.data.ResultadoEnvioAnotacoes
import br.com.alura.gestbov.data.TipoAnotacao
import br.com.alura.gestbov.api.CriarAnotacaoCampoRequest
import br.com.alura.gestbov.api.paraInstanteApi
import br.com.alura.gestbov.data.PesagemPendente
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.combine
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import java.util.UUID
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.alura.gestbov.api.AnimalDto
import br.com.alura.gestbov.api.AplicacaoSanitaria
import br.com.alura.gestbov.api.CriarAplicacaoRequest
import br.com.alura.gestbov.api.DetalheAnimal
import br.com.alura.gestbov.api.ItemSanitario
import br.com.alura.gestbov.api.paraAplicacoes
import br.com.alura.gestbov.api.paraDetalheAnimal
import br.com.alura.gestbov.api.paraItensSanitarios
import br.com.alura.gestbov.api.ApiClient
import br.com.alura.gestbov.api.CriarPesagemRequest
import br.com.alura.gestbov.api.LoteCriarRequest
import br.com.alura.gestbov.api.LoteDto
import br.com.alura.gestbov.api.LoginRequest
import br.com.alura.gestbov.api.PastoCriarRequest
import br.com.alura.gestbov.api.ParceiroCriarRequest
import br.com.alura.gestbov.api.ParceiroRemoto
import br.com.alura.gestbov.api.paraParceiros
import br.com.alura.gestbov.api.paraNomes
import br.com.alura.gestbov.api.ProtocoloRemoto
import br.com.alura.gestbov.api.RecusaLocal
import br.com.alura.gestbov.api.ehRecusaDeEstoque
import br.com.alura.gestbov.api.motivoSemEstoque
import br.com.alura.gestbov.api.paraProtocolos
import br.com.alura.gestbov.api.ProtocoloCriarRequest
import br.com.alura.gestbov.api.ProtocoloItemRequest
import br.com.alura.gestbov.api.origemParaApi
import br.com.alura.gestbov.api.PastoDto
import br.com.alura.gestbov.api.UsuarioDto
import br.com.alura.gestbov.api.garantirSucesso
import br.com.alura.gestbov.api.mensagemDaApi
import br.com.alura.gestbov.api.mensagemDeLogin
import br.com.alura.gestbov.api.paraAnimalLocal
import br.com.alura.gestbov.api.paraAtualizarRequest
import br.com.alura.gestbov.api.paraCriarRequest
import br.com.alura.gestbov.api.paraDataApi
import br.com.alura.gestbov.api.sexoLocalDe
import br.com.alura.gestbov.bastao.BastaoBluetooth
import br.com.alura.gestbov.campo.ServicoCampo
import br.com.alura.gestbov.campo.textoServicoCampo
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.DestinoMover
import br.com.alura.gestbov.data.FalhaMover
import br.com.alura.gestbov.data.ResultadoMoverVarios
import br.com.alura.gestbov.data.comDestino
import br.com.alura.gestbov.data.jaEstaNoDestino
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.Fornecedor
import br.com.alura.gestbov.data.TipoEvento
import br.com.alura.gestbov.data.AppDatabase
import br.com.alura.gestbov.data.BackupPendentes
import android.net.Uri
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import br.com.alura.gestbov.data.Sessao
import br.com.alura.gestbov.data.SessionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.util.Calendar
import java.util.Locale
import androidx.room.withTransaction
import br.com.alura.gestbov.api.MovimentacaoDto
import br.com.alura.gestbov.api.deDataParaMillis
import br.com.alura.gestbov.balanca.BalancaBluetooth
import java.time.OffsetDateTime
import kotlinx.coroutines.flow.first
import br.com.alura.gestbov.data.FilaTransferencias
import br.com.alura.gestbov.data.EnviadorEdicao
import br.com.alura.gestbov.data.FilaEdicoes
import br.com.alura.gestbov.data.TransferenciaPendente
import br.com.alura.gestbov.data.EnviadorTransferencia
import br.com.alura.gestbov.api.TransferirLoteRequest
import br.com.alura.gestbov.api.cargoNaoPode
import br.com.alura.gestbov.api.AtualizarAnimalRequest
import br.com.alura.gestbov.api.GestBovApi

/** Marca que vai na observação da aplicação para achar ela na base (conferência sem duplicar). */
internal fun marcaDaChave(chave: String) = "ref:$chave"

/** Acrescenta a marca à observação (a base guarda e devolve esse campo). */
internal fun observacaoComChave(observacao: String?, chave: String): String =
    listOfNotNull(observacao?.takeIf { it.isNotBlank() }, marcaDaChave(chave))
        .joinToString(" · ")


/**
 * As filas do que foi feito no curral e ainda não subiu: pesagens, aplicações, anotações e
 * trocas de lote/pasto. Antes ficavam dentro do GestBovViewModel; aqui podem ser usadas
 * também pelo envio em segundo plano ([EnvioPendentesWorker]), com o app fechado.
 * Recusa definitiva da base vira um aviso no histórico do animal.
 */
class EnvioPendentes(
    private val db: AppDatabase,
    private val api: GestBovApi,
    private val resolvedor: ResolvedorBase,
    /** A base recusou um registro da fila: vira notificação (o detalhe vai para o histórico). */
    private val aoRecusarRegistro: (descricao: String) -> Unit = {}
) {
    /**
     * Fila de pesagens (envio, recusa, reenvio). A lógica está em [FilaPesagens];
     * aqui só ligamos ela à base, ao Room e ao histórico. Lazy: [api] é criado depois deste ponto.
     */
    val pesagens by lazy {
        FilaPesagens(
            dao = db.pesagemPendenteDao(),
            buscarAnimal = { db.animalDao().porId(it) },
            enviador = { remotoId, dataMillis, peso, chave ->
                val resposta = api.registrarPesagem(
                    remotoId,
                    CriarPesagemRequest(data = dataMillis.paraDataApi(), peso = peso),
                    chave
                ).garantirSucesso()
                liberarFotos(chave, idDaPesagem(resposta.body()), remotoId)
            },
            conferidor = ConferidorPesagem { remotoId, p -> pesagemJaNaBase(remotoId, p) },
            aoRecusar = { p, motivo ->
                recusarFotos(p, motivo)
                aoRecusarRegistro("Pesagem do brinco ${p.brinco} (${p.peso.pesoTexto()} kg)")
                // a base recusar (animal excluído, dado inválido...) é definitivo: o motivo vai para o histórico
                registrar(
                    listOfNotNull(
                        evento(
                            p.fazendaId, TipoEvento.PESAGEM, p.brinco,
                            "Pesagem NÃO registrada: ${p.peso.pesoTexto()} kg",
                            "A base recusou o envio ($motivo)."
                        )
                    )
                )
            }
        )
    }

    /**
     * A base já tem esta pesagem? Não existe GET de pesagens, então olha a linha do tempo do dia
     * (só do tipo pesagem): mesmo animal, mesma data e mesmo peso. Lança exceção se a base não
     * respondeu, e quem chama deixa a pesagem esperando em vez de arriscar duplicar.
     */
    private suspend fun pesagemJaNaBase(remotoId: String, p: PesagemPendente): Boolean {
        val dia = p.dataMillis.paraDataApi()
        var cursor: String? = null
        var paginas = 0
        do {
            val pagina = api.listarMovimentacoes(
                de = dia, ate = dia, tipos = TipoEvento.PESAGEM, cursor = cursor
            )
            val achou = pagina.items.firstOrNull { m ->
                m.tipo == TipoEvento.PESAGEM && m.animal?.id == remotoId && m.data == dia &&
                        m.resumo?.peso?.let { kotlin.math.abs(it - p.peso) < 0.05 } == true &&
                        registradaDepoisDe(m.criadoEm, p.criadoEm)
            }
            if (achou != null) {
                liberarFotos(p.chave, achou.id, remotoId)
                return true
            }
            cursor = pagina.proximoCursor
            paginas++
        } while (cursor != null && paginas < MAX_PAGINAS_CONFERENCIA)
        return false
    }

    /** O id que a base deu à pesagem (no 201 e também no 200 do reenvio). */
    private fun idDaPesagem(corpo: JsonElement?): String? =
        corpo?.takeIf { it.isJsonObject }?.asJsonObject?.get("id")
            ?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

    /**
     * A pesagem está na base: as fotos dela ganham o id e podem subir. Falha aqui nunca vira falha
     * da pesagem, que já foi registrada.
     */
    private suspend fun liberarFotos(chave: String?, pesagemId: String?, remotoId: String) {
        if (chave.isNullOrBlank() || pesagemId.isNullOrBlank()) return
        tentar("ligação das fotos") { db.fotoPesagemDao().vincularPesagem(chave, pesagemId, remotoId) }
        tentar("ligação dos pesados do dia") { db.pesadoDoDiaDao().vincularPesagem(chave, pesagemId, remotoId) }
    }

    /** A base recusou a pesagem: as fotos dela ficam recusadas junto, sem subir. */
    private suspend fun recusarFotos(p: PesagemPendente, motivo: String) {
        if (p.chave.isBlank()) return
        tentar("pesados do dia") { db.pesadoDoDiaDao().excluirDaPesagem(p.chave) }
        tentar("recusa das fotos") {
            db.fotoPesagemDao().recusarDaPesagem(
                p.fazendaId, p.chave, "A base recusou a pesagem desta foto ($motivo)."
            )
        }
    }

    /**
     * Fila das anotações de campo (envio, espera, recusa). A lógica está em [FilaAnotacoes];
     * aqui só ligamos ela à base e ao Room. Lazy: [api] é criado depois deste ponto.
     */
    val anotacoes by lazy {
        FilaAnotacoes(
            dao = db.anotacaoCampoDao(),
            buscarAnimal = { db.animalDao().porId(it) },
            enviador = EnviadorAnotacao { a, remotoId ->
                api.criarAnotacaoCampo(
                    CriarAnotacaoCampoRequest(
                        tipo = a.tipo,
                        urgente = a.urgente,
                        observacao = a.observacao.trim().ifBlank { null },
                        animalId = remotoId,
                        brinco = a.brinco?.takeIf { it.isNotBlank() },
                        data = a.dataMillis.paraDataApi(),
                        registradoEm = a.dataMillis.paraInstanteApi()
                    ),
                    // mesma chave em todo reenvio. Anotação antiga sem chave ganha uma fixa (do id),
                    // para um timeout seguido de reenvio não gravar duas vezes
                    a.chave.ifBlank {
                        UUID.nameUUIDFromBytes("anotacao-${a.fazendaId}-${a.id}".toByteArray()).toString()
                    }
                ).garantirSucesso()
            }
        )
    }

    /**
     * Fila de aplicações (envio, conferência, recusa). A lógica está em [FilaAplicacoes]; aqui só
     * ligamos ela à base, ao Room e ao histórico. Lazy: [api] é criado depois deste ponto.
     */
    val aplicacoes by lazy {
        FilaAplicacoes(
            dao = db.aplicacaoPendenteDao(),
            buscarAnimal = { db.animalDao().porId(it) },
            enviador = { remotoId, p ->
                val protocoloId = br.com.alura.gestbov.api.protocoloDoItem(p.itemId)
                if (protocoloId != null) api.aplicarProtocolo(
                    remotoId, br.com.alura.gestbov.api.AplicarProtocoloRequest(protocoloId, p.dataMillis.paraDataApi()), p.chave
                ).garantirSucesso()
                else api.criarAplicacao(
                    remotoId,
                    CriarAplicacaoRequest(
                        p.itemId, p.dose, p.dataMillis.paraDataApi(),
                        if (p.chave.isBlank()) p.observacao.ifBlank { null }
                        else observacaoComChave(p.observacao, p.chave)
                    ),
                    p.chave.ifBlank { null }
                ).garantirSucesso()
            },
            conferidor = { remotoId, chave ->
                api.listarAplicacoes(remotoId).paraAplicacoes()
                    .any { it.observacao?.contains(marcaDaChave(chave)) == true }
            },
            aoRecusar = { p, motivo -> registrarRecusaAplicacao(p, motivo) }
        )
    }

    val transferencias by lazy {
        FilaTransferencias(
            dao = db.transferenciaPendenteDao(),
            buscarAnimal = { db.animalDao().porId(it) },
            enviador = EnviadorTransferencia { remotoId, lote, pasto ->
                // só o pasto: o lote em que o animal está na base diz se dá
                val loteAtual = if (lote == null) loteNaBase(remotoId) else null
                val destino = resolvedor.destino(loteAtual, lote, pasto)
                val pode = destino as? br.com.alura.gestbov.data.DestinoNaBase.Pode
                val loteId = (if (pode != null) pode.lote else lote)?.let { resolvedor.lote(it) }
                if (loteId != null) {
                    api.transferirLote(TransferirLoteRequest(listOf(remotoId), loteId)).garantirSucesso()
                }
                if (destino is br.com.alura.gestbov.data.DestinoNaBase.PastoDeOutroEstagio) throw RecusaLocal(
                    (if (loteId != null) "o estágio foi trocado, mas o pasto não: " else "") + destino.motivo
                )
                // o pasto só vai sozinho quando o lote não tem pasto (com pasto, a base usa o do lote)
                val pastoId = pasto?.takeIf { pode?.pastoAvulso == true }?.let { resolvedor.pasto(it) }
                if (pastoId != null) try {
                    api.atualizarAnimal(remotoId, AtualizarAnimalRequest(pastoId = pastoId)).garantirSucesso()
                } catch (e: HttpException) {
                    // sem isto a troca ficaria na fila para sempre, travando as outras
                    if (e.cargoNaoPode()) throw RecusaLocal(
                        if (loteId != null) "o estágio foi trocado, mas seu cargo não pode escolher o pasto"
                        else "seu cargo não pode trocar só o pasto"
                    )
                    throw e
                }
            },
            aoRecusar = { t, motivo ->
                aoRecusarRegistro("Troca de lote/pasto do brinco ${t.brinco}")
                registrar(
                    listOfNotNull(
                        evento(
                            t.fazendaId, TipoEvento.TRANSFERENCIA, t.brinco,
                            "Transferência NÃO registrada na base",
                            "A base recusou ($motivo). Na próxima sincronização o animal volta ao estágio/pasto da base."
                        )
                    )
                )
            }
        )
    }

    val edicoes by lazy {
        FilaEdicoes(
            dao = db.edicaoPendenteDao(),
            buscarAnimal = { db.animalDao().porId(it) },
            enviador = EnviadorEdicao { remotoId, animal, categoriaAlterada ->
                val (loteId, pastoId) = resolvedor.loteEPasto(animal.lote, animal.pasto)
                val paiId = animal.pai?.takeIf { it.isNotBlank() }?.let { resolvedor.idPorCodigo(it) }
                val maeId = animal.matriz?.takeIf { it.isNotBlank() }?.let { resolvedor.idPorCodigo(it) }
                api.atualizarAnimal(
                    remotoId,
                    animal.paraAtualizarRequest(loteId, pastoId, paiId, maeId, enviarCategoria = categoriaAlterada)
                ).garantirSucesso()
            },
            aoRecusar = { e, motivo ->
                aoRecusarRegistro("Edição do brinco ${e.brinco}")
                registrar(
                    listOfNotNull(
                        evento(
                            e.fazendaId, TipoEvento.TRANSFERENCIA, e.brinco,
                            "Edição NÃO registrada na base",
                            "A base recusou ($motivo). Na próxima sincronização o animal volta ao cadastro da base."
                        )
                    )
                )
            }
        )
    }

    val mortes by lazy {
        br.com.alura.gestbov.data.FilaMortes(
            dao = db.mortePendenteDao(),
            buscarAnimal = { db.animalDao().porId(it) },
            temPendencia = { temPendencia(it) },
            enviador = { enviarMorte(it) },
            aoConcluir = { concluirMorte(it) },
            aoRecusar = { m, motivo ->
                aoRecusarRegistro("Morte do brinco ${m.brinco}")
                registrar(
                    listOf(
                        evento(
                            m.fazendaId, TipoEvento.SAIDA, m.brinco, "Morte NÃO registrada na base",
                            "A base recusou ($motivo). O animal voltou para o rebanho do celular."
                        )
                    )
                )
            }
        )
    }

    /** Ainda há algo deste animal para subir? A base não aceita depois da morte. */
    suspend fun temPendencia(animalId: Long): Boolean {
        val fazendaId = db.animalDao().porId(animalId)?.fazendaId ?: return false
        return db.pesagemPendenteDao().listar(fazendaId).any { it.animalId == animalId } ||
                db.aplicacaoPendenteDao().listar(fazendaId).any { it.animalId == animalId } ||
                db.transferenciaPendenteDao().doAnimal(animalId) != null ||
                db.edicaoPendenteDao().doAnimal(animalId) != null
    }

    suspend fun enviarMorte(m: br.com.alura.gestbov.data.MortePendente) {
        api.registrarSaida(
            m.remotoId, br.com.alura.gestbov.api.RegistrarSaidaRequest("morto", m.data, m.causa), m.chave
        ).garantirSucesso()
    }

    /** A base gravou: o animal sai do celular, e a morte fica no histórico. */
    suspend fun concluirMorte(m: br.com.alura.gestbov.data.MortePendente) {
        db.withTransaction {
            db.animalDao().porId(m.animalId)?.let { db.animalDao().excluir(it) }
            db.mortePendenteDao().excluirDoAnimal(m.animalId)
        }
        val hoje = System.currentTimeMillis().paraDataApi() == m.data
        val base = evento(m.fazendaId, TipoEvento.SAIDA, m.brinco, "Morte registrada", m.causa?.let { "Causa: $it" })
        registrar(
            listOf(if (hoje) base else base.copy(dataHora = m.data.deDataParaMillis() ?: base.dataHora, comHora = false))
        )
    }

    /**
     * Sobe tudo o que está na fila, na ordem: aplicações, pesagens, edições, transferências, anotações
     * e, por último, mortes.
     * Cada fila para sozinha se faltar rede; uma não trava as outras.
     */
    suspend fun enviarTudo(fazendaId: String) {
        tentar("aplicações") { aplicacoes.enviar(fazendaId) }
        tentar("pesagens") { pesagens.enviar(fazendaId) }
        tentar("edições") { edicoes.enviar(fazendaId) }
        tentar("transferências") { transferencias.enviar(fazendaId) }
        tentar("anotações") { avisarAnotacoesRecusadas(anotacoes.enviar(fazendaId)) }
        tentar("mortes") { mortes.enviar(fazendaId) }
    }

    /** Anotações que a base recusou nesta rodada viram notificação. */
    fun avisarAnotacoesRecusadas(r: ResultadoEnvioAnotacoes) {
        if (r.recusadas > 0) {
            aoRecusarRegistro(if (r.recusadas == 1) "Uma anotação de campo" else "${r.recusadas} anotações de campo")
        }
    }

    private suspend fun tentar(nome: String, bloco: suspend () -> Unit) {
        try {
            bloco()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Envio de $nome falhou: $e")
        }
    }

    /** Nome do lote em que o animal está na base agora. */
    private suspend fun loteNaBase(remotoId: String): String? {
        val o = api.detalheAnimal(remotoId).takeIf { it.isJsonObject }?.asJsonObject ?: return null
        val dados = o.get("animal")?.takeIf { it.isJsonObject }?.asJsonObject ?: o
        return dados.get("lote_nome")?.takeIf { it.isJsonPrimitive }?.asString
    }

    private suspend fun registrarRecusaAplicacao(p: AplicacaoPendente, motivo: String) {
        aoRecusarRegistro("Aplicação de ${p.itemNome} no brinco ${p.brinco}")
        registrar(
            listOfNotNull(
                evento(
                    p.fazendaId, TipoEvento.APLICACAO, p.brinco,
                    "Aplicação NÃO registrada: ${p.itemNome}",
                    "A base recusou o envio ($motivo)."
                )
            )
        )
    }

    private fun evento(fazendaId: String, tipo: String, brinco: String, titulo: String, detalhe: String?) = Evento(
        fazendaId = fazendaId,
        tipo = tipo,
        brinco = brinco,
        titulo = titulo,
        detalhe = detalhe?.takeIf { it.isNotBlank() },
        dataHora = System.currentTimeMillis(),
        comHora = true
    )

    /** O histórico nunca derruba o envio: falha aqui só vai para o log. */
    private suspend fun registrar(eventos: List<Evento>) {
        if (eventos.isEmpty()) return
        try {
            db.eventoDao().inserir(eventos)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Histórico: não consegui gravar: $e")
        }
    }

    private fun Double.pesoTexto(): String =
        String.format(Locale.forLanguageTag("pt-BR"), "%.1f", this).trimEnd('0').trimEnd(',')

    /**
     * A pesagem da base foi gravada depois que esta foi feita no celular? Uma pesagem igual (mesmo
     * dia e peso) que já existia ANTES é outra pesagem, e não pode tirar esta da fila. Folga de
     * 30 min para o relógio do celular adiantado. Sem a hora na resposta, vale como antes.
     */
    private fun registradaDepoisDe(criadoEmApi: String?, criadoNoCelular: Long): Boolean {
        val texto = criadoEmApi?.trim()?.takeIf { it.isNotEmpty() } ?: return true
        val millis = runCatching { java.time.OffsetDateTime.parse(texto).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching {
                java.time.LocalDateTime.parse(texto).atZone(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrNull()
            ?: return true
        return millis >= criadoNoCelular - FOLGA_RELOGIO_MS
    }

    private companion object {
        const val FOLGA_RELOGIO_MS = 30 * 60_000L
        const val TAG = "EnvioPendentes"
        const val MAX_PAGINAS_CONFERENCIA = 50
    }
}
