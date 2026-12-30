package br.com.alura.gestbov.api

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import java.time.LocalDate

/*
 * Protocolos sanitários de um animal: o vínculo, as etapas e o que falta fazer.
 *
 * As situações são as de app/pendencias.py do backend (docs/protocolos.md, Vínculo e pendências).
 * As ROTAS ainda não existem lá: os nomes de campo daqui são a proposta do app. Quando saírem, o
 * que mudar se acerta neste arquivo e nas rotas de GestBovApi.kt; as telas só conhecem as classes
 * abaixo. Enquanto a base não responder à lista de pendências, o app esconde a função inteira.
 */

// ==================================================================== situações

/** O que a situação pede de quem está no curral. */
enum class GrupoEtapa { APLICAR, DECIDIR, NADA_AGORA, RESOLVIDA }

enum class SituacaoEtapa(val codigo: String, val grupo: GrupoEtapa, val rotulo: String) {
    ATRASADA("atrasada", GrupoEtapa.APLICAR, "Atrasada"),
    PENDENTE("pendente", GrupoEtapa.APLICAR, "Para aplicar"),
    INCOMPLETA("incompleta", GrupoEtapa.APLICAR, "Faltou produto"),
    FORA_DA_JANELA("fora_da_janela", GrupoEtapa.DECIDIR, "Passou da idade"),
    SEM_DATA("sem_data", GrupoEtapa.DECIDIR, "Falta o nascimento"),
    REQUER_DECISAO("requer_decisao", GrupoEtapa.DECIDIR, "Precisa decidir"),
    AGUARDANDO_REFERENCIA("aguardando_referencia", GrupoEtapa.DECIDIR, "Falta uma data"),
    /** Situação que esta versão do app não conhece: nunca oferece aplicar. */
    DESCONHECIDA("", GrupoEtapa.DECIDIR, "Veja no site"),
    DISPONIVEL("disponivel", GrupoEtapa.NADA_AGORA, "Quando precisar"),
    PROGRAMADA("programada", GrupoEtapa.NADA_AGORA, "Marcada"),
    PREVISTA("prevista", GrupoEtapa.NADA_AGORA, "Prevista"),
    SUSPENSA("suspensa", GrupoEtapa.NADA_AGORA, "Suspensa"),
    AGUARDANDO_ETAPA("aguardando_etapa", GrupoEtapa.NADA_AGORA, "Espera a etapa anterior"),
    ANTERIOR_AO_VINCULO("anterior_ao_vinculo", GrupoEtapa.NADA_AGORA, "Antes de entrar no protocolo"),
    NAO_SE_APLICA("nao_se_aplica", GrupoEtapa.NADA_AGORA, "Não é para este animal"),
    REALIZADA("realizada", GrupoEtapa.RESOLVIDA, "Feita"),
    FEITA_FORA("feita_fora", GrupoEtapa.RESOLVIDA, "Feita fora"),
    DISPENSADA("dispensada", GrupoEtapa.RESOLVIDA, "Dispensada");

    companion object {
        fun de(codigo: String?): SituacaoEtapa =
            entries.firstOrNull { it.codigo.isNotEmpty() && it.codigo == codigo?.trim()?.lowercase() } ?: DESCONHECIDA
    }
}

// ==================================================================== o que as telas usam

data class ItemDaEtapa(
    val itemId: String,
    val nome: String,
    val dose: Double?,
    val unidade: String?,
    /** Etapa incompleta: este produto ainda não foi aplicado. */
    val falta: Boolean = false
)

data class EtapaDoProtocolo(
    val id: String,
    val nome: String,
    val ordem: Int,
    /** Como a base calculou, no dia em que foi lida. Na tela, usar [em]. */
    val situacao: SituacaoEtapa,
    /** yyyy-MM-dd */
    val prevista: String?,
    /** Último dia no prazo, inclusive (yyyy-MM-dd). */
    val limite: String?,
    val aviso: String?,
    val itens: List<ItemDaEtapa>,
    /** Etapa por idade: a idade máxima é limite de segurança, e não só prazo. */
    val porIdade: Boolean = false,
    val idadeMaxMeses: Int? = null,
    /** A base disse se há idade máxima (mesmo que seja "não há")? */
    val informouIdadeMax: Boolean = true
) {
    /** Os produtos que uma aplicação de agora precisa levar. */
    val paraAplicar: List<ItemDaEtapa> get() = itens.filter { it.falta }.ifEmpty { itens }

    /** Dá para registrar a aplicação por aqui? */
    val podeAplicar: Boolean
        get() = itens.isNotEmpty() && (situacao.grupo == GrupoEtapa.APLICAR || situacao == SituacaoEtapa.DISPONIVEL)

    /**
     * A etapa como está em [hoje] (yyyy-MM-dd). Sem internet, o que foi guardado ontem envelhece:
     * o que estava previsto vence, e o que vencia atrasa.
     *
     * Etapa por idade que passou do limite NUNCA vira "atrasada, aplique": sem ter certeza de que o
     * animal ainda está na idade, vira [SituacaoEtapa.FORA_DA_JANELA].
     */
    fun em(hoje: String, nascimento: LocalDate?): EtapaDoProtocolo {
        val aberta = situacao.grupo == GrupoEtapa.APLICAR || situacao in ESPERANDO_DATA
        if (!aberta) return this
        val passouDoLimite = limite != null && limite < hoje
        val foraDaIdade = porIdade && when {
            idadeMaxMeses != null && nascimento != null -> dataDaIdade(nascimento, idadeMaxMeses).toString() < hoje
            idadeMaxMeses != null || !informouIdadeMax -> passouDoLimite
            else -> false
        }
        val nova = when {
            foraDaIdade -> SituacaoEtapa.FORA_DA_JANELA
            // suspensa só volta quando a base disser
            situacao == SituacaoEtapa.INCOMPLETA || situacao == SituacaoEtapa.SUSPENSA -> situacao
            prevista == null || prevista > hoje -> situacao
            passouDoLimite -> SituacaoEtapa.ATRASADA
            else -> SituacaoEtapa.PENDENTE
        }
        if (nova == situacao) return this
        return copy(situacao = nova, aviso = if (nova == SituacaoEtapa.FORA_DA_JANELA) AVISO_FORA_DA_IDADE else null)
    }

    private companion object {
        val ESPERANDO_DATA = setOf(SituacaoEtapa.PREVISTA, SituacaoEtapa.PROGRAMADA, SituacaoEtapa.SUSPENSA)
    }
}

const val AVISO_FORA_DA_IDADE = "Passou da idade máxima desta etapa. Não aplique: fale com o veterinário."

/** O dia em que completa [meses], na conta da base: sem o dia no mês (31/08 + 6), é o dia 1º seguinte. */
fun dataDaIdade(nascimento: LocalDate, meses: Int): LocalDate {
    val mes = nascimento.withDayOfMonth(1).plusMonths(meses.toLong())
    return if (nascimento.dayOfMonth <= mes.lengthOfMonth()) mes.withDayOfMonth(nascimento.dayOfMonth)
    else mes.plusMonths(1)
}

/** O animal num protocolo. Um animal pode estar em vários. */
data class ProtocoloDoAnimal(
    /** Id do vínculo. */
    val id: String,
    val protocoloId: String?,
    val nome: String,
    val inicio: String?,
    val etapas: List<EtapaDoProtocolo>
)

/** Uma etapa que pede ação, de um animal da fazenda. */
data class PendenciaDaFazenda(
    val animalId: String,
    val brinco: String,
    val vinculoId: String,
    val protocolo: String,
    val etapa: EtapaDoProtocolo
)

/** Atrasadas primeiro, depois as de hoje, as que pedem decisão, as que ainda vêm e as resolvidas. */
fun List<EtapaDoProtocolo>.emOrdem(): List<EtapaDoProtocolo> =
    sortedWith(compareBy({ it.situacao.ordinal }, { it.prevista ?: "9999" }, { it.ordem }))

/** A mesma etapa para vários animais: é assim que se trabalha no curral. */
data class GrupoPendencia(
    val protocolo: String,
    val etapa: String,
    val itens: List<ItemDaEtapa>,
    val pendencias: List<PendenciaDaFazenda>
) {
    val chave: String get() = pendencias.first().etapa.id
    val atrasadas: Int get() = pendencias.count { it.etapa.situacao == SituacaoEtapa.ATRASADA }
}

/** Só as do [grupo], juntas por etapa; o que tem mais atrasada vem antes. */
fun List<PendenciaDaFazenda>.porEtapa(grupo: GrupoEtapa): List<GrupoPendencia> =
    filter { it.etapa.situacao.grupo == grupo }
        .groupBy { it.etapa.id }
        .map { (_, lista) ->
            GrupoPendencia(
                lista.first().protocolo, lista.first().etapa.nome, lista.first().etapa.itens,
                lista.sortedWith(compareBy({ it.etapa.situacao.ordinal }, { it.etapa.prevista ?: "9999" }, { it.brinco }))
            )
        }
        .sortedWith(compareByDescending<GrupoPendencia> { it.atrasadas }.thenByDescending { it.pendencias.size }.thenBy { it.etapa })

// ==================================================================== o que vai para a base

/** POST /animais/{id}/protocolos */
data class VincularProtocoloRequest(
    @SerializedName("protocolo_id") val protocoloId: String,
    val inicio: String
)

/** POST /animais/{id}/protocolos/{vinculo}/encerrar */
data class EncerrarProtocoloRequest(val motivo: String)

data class DoseAplicada(@SerializedName("item_id") val itemId: String, val dose: Double)

/**
 * POST /animais/{id}/protocolos/{vinculo}/execucoes. [situacao] é a de protocolo_execucoes:
 * realizada (com [itens]), externa, programada ou dispensada (com [justificativa]).
 */
data class ExecucaoRequest(
    @SerializedName("etapa_id") val etapaId: String,
    val situacao: String,
    val data: String,
    val itens: List<DoseAplicada>? = null,
    val justificativa: String? = null
)

// ==================================================================== leitura (tolerante)

private fun JsonElement?.lista(vararg chaves: String): List<JsonObject> {
    if (this == null || isJsonNull) return emptyList()
    if (isJsonArray) return asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
    if (isJsonObject) for (chave in chaves) {
        val v = asJsonObject.get(chave)
        if (v != null && v.isJsonArray) return v.lista()
    }
    return emptyList()
}

private fun JsonObject.txt(vararg chaves: String): String? {
    for (c in chaves) {
        val v = get(c) ?: continue
        if (v.isJsonPrimitive) v.asString.trim().takeIf { it.isNotEmpty() }?.let { return it }
    }
    return null
}

private fun JsonObject.num(vararg chaves: String): Double? = txt(*chaves)?.replace(',', '.')?.toDoubleOrNull()

private fun JsonObject.paraEtapa(): EtapaDoProtocolo? {
    val id = txt("etapa_id", "id") ?: return null
    val faltam = get("faltam")?.takeIf { it.isJsonArray }?.asJsonArray
        ?.mapNotNull { e -> e.takeIf { it.isJsonPrimitive }?.asString }.orEmpty().toSet()
    return EtapaDoProtocolo(
        id = id,
        nome = txt("etapa_nome", "nome") ?: "Etapa",
        ordem = num("ordem")?.toInt() ?: 0,
        situacao = SituacaoEtapa.de(txt("estado", "situacao")),
        prevista = txt("prevista", "data_prevista")?.take(10),
        limite = txt("limite", "data_limite")?.take(10),
        aviso = txt("aviso"),
        itens = get("itens").lista().mapNotNull { o ->
            val item = o.txt("item_id") ?: return@mapNotNull null
            ItemDaEtapa(
                item, o.txt("item_nome", "nome") ?: "Produto", o.num("dose"),
                o.txt("unidade_aplicacao", "unidade"), falta = item in faltam
            )
        },
        porIdade = txt("gatilho") == "idade" || num("idade_max_meses") != null,
        idadeMaxMeses = num("idade_max_meses")?.toInt(),
        informouIdadeMax = has("idade_max_meses")
    )
}

/** GET /animais/{id}/protocolos: só os vínculos abertos. */
fun JsonElement.paraProtocolosDoAnimal(): List<ProtocoloDoAnimal> = lista("items", "itens", "protocolos", "data")
    .filter { it.txt("encerrado_em") == null }
    .mapNotNull { o ->
        ProtocoloDoAnimal(
            id = o.txt("vinculo_id", "id") ?: return@mapNotNull null,
            protocoloId = o.txt("protocolo_id"),
            nome = o.txt("protocolo_nome", "nome") ?: "Protocolo",
            inicio = o.txt("inicio")?.take(10),
            etapas = o.get("etapas").lista().mapNotNull { it.paraEtapa() }
        )
    }

/** GET /protocolos/pendencias: uma linha por animal e etapa. */
fun JsonElement.paraPendencias(): List<PendenciaDaFazenda> = lista("items", "itens", "pendencias", "data")
    .mapNotNull { o ->
        PendenciaDaFazenda(
            animalId = o.txt("animal_id") ?: return@mapNotNull null,
            brinco = o.txt("brinco", "animal_brinco") ?: "sem brinco",
            vinculoId = o.txt("vinculo_id") ?: return@mapNotNull null,
            protocolo = o.txt("protocolo_nome", "protocolo") ?: "Protocolo",
            etapa = (o.get("etapa")?.takeIf { it.isJsonObject }?.asJsonObject ?: o).paraEtapa() ?: return@mapNotNull null
        )
    }

// ==================================================================== aplicar no manejo

/** A primeira etapa de um protocolo da fazenda: é a única que a base aplica por enquanto. */
data class ProtocoloParaAplicar(
    val id: String,
    val nome: String,
    val etapa: String,
    val totalEtapas: Int,
    val itens: List<ItemDaEtapa>,
    /** item_id -> saldo, na unidade da dose. */
    val saldos: Map<String, Double>,
    /** Sexo.MACHO, Sexo.FEMEA ou null (os dois). */
    val sexo: String?,
    val porIdade: Boolean,
    val idadeMin: Int?,
    val idadeMax: Int?
) {
    /** "Ivomec 5 ml + Vacina Y 2 ml" */
    val produtos: String
        get() = itens.joinToString(" + ") { i ->
            listOfNotNull(i.nome, i.dose?.let { it.toString().removeSuffix(".0").replace('.', ',') }, i.unidade).joinToString(" ")
        }

    /** "Só fêmea, de 3 a 8 meses". null = vale para todos. */
    val regra: String?
        get() {
            val quem = when (sexo) { null -> null; br.com.alura.gestbov.data.Sexo.FEMEA -> "só fêmea"; else -> "só macho" }
            val idade = if (!porIdade) null else when {
                idadeMin != null && idadeMax != null -> "de $idadeMin a $idadeMax meses"
                idadeMax != null -> "até $idadeMax meses"
                idadeMin != null -> "a partir de $idadeMin meses"
                else -> null
            }
            return listOfNotNull(quem, idade).joinToString(", ").ifEmpty { null }?.replaceFirstChar { it.uppercase() }
        }

    /** Por que este animal não pode receber em [dia]; null = pode. A mesma conta da base (motivo_da_recusa). */
    fun recusa(sexoAnimal: String, nascimento: LocalDate?, dia: LocalDate): String? = when {
        sexo != null && sexo != sexoAnimal -> if (sexo == br.com.alura.gestbov.data.Sexo.FEMEA) "só pode em fêmea" else "só pode em macho"
        !porIdade -> null
        nascimento == null -> "sem data de nascimento"
        dia < dataDaIdade(nascimento, idadeMin ?: 0) -> "ainda não tem $idadeMin ${if (idadeMin == 1) "mês" else "meses"}"
        idadeMax != null && dia > dataDaIdade(nascimento, idadeMax) -> "passou de $idadeMax ${if (idadeMax == 1) "mês" else "meses"}"
        else -> null
    }
}

/** GET /protocolos: os ativos, com a primeira etapa. Base antiga (sem etapas): os itens soltos. */
fun JsonElement.paraProtocolosParaAplicar(): List<ProtocoloParaAplicar> = lista("items", "itens", "protocolos", "data")
    .filter { it.txt("ativo") != "false" && it.txt("deleted_at") == null }
    .mapNotNull { o ->
        val etapas = o.get("etapas").lista().sortedBy { it.num("ordem") ?: 0.0 }
        val etapa = etapas.firstOrNull()
        val itens = (etapa ?: o).get("itens").lista().filter { it.txt("item_id") != null }
        if (itens.isEmpty()) return@mapNotNull null
        ProtocoloParaAplicar(
            id = o.txt("id") ?: return@mapNotNull null,
            nome = o.txt("nome") ?: return@mapNotNull null,
            etapa = etapa?.txt("nome").orEmpty(),
            totalEtapas = etapas.size.coerceAtLeast(1),
            itens = itens.map {
                ItemDaEtapa(it.txt("item_id")!!, it.txt("item_nome", "nome") ?: "Produto", it.num("dose"), it.txt("unidade_aplicacao", "unidade"))
            },
            saldos = itens.mapNotNull { i -> i.num("saldo")?.let { i.txt("item_id")!! to it } }.toMap(),
            sexo = sexoLocalDe(etapa?.txt("filtro_sexo")),
            porIdade = etapa?.txt("gatilho") == "idade",
            idadeMin = etapa?.num("idade_min_meses")?.toInt(),
            idadeMax = etapa?.num("idade_max_meses")?.toInt()
        )
    }
    .sortedBy { it.nome.lowercase() }

/** POST /animais/{id}/protocolo: aplica todos os produtos da primeira etapa. */
data class AplicarProtocoloRequest(
    @SerializedName("protocolo_id") val protocoloId: String,
    val data: String
)

/** Da resposta: o fim da carência do animal (yyyy-MM-dd). */
fun JsonElement.carenciaDoAnimal(): String? =
    takeIf { it.isJsonObject }?.asJsonObject?.get("animal")?.takeIf { it.isJsonObject }?.asJsonObject?.txt("carencia_ate")?.take(10)

private const val ITEM_PROTOCOLO = "protocolo:"

/** No manejo e na fila do celular, o protocolo entra no lugar do produto, com este id. */
fun ProtocoloParaAplicar.comoItem() = ItemSanitario(
    id = ITEM_PROTOCOLO + id,
    nome = if (nome.startsWith("protocolo", ignoreCase = true)) nome else "Protocolo $nome",
    categoria = "protocolo", unidadeAplicacao = "", carenciaDias = null, saldoAplicacao = null
)

/** O id do protocolo, se [itemId] for de um; null = é um produto. */
fun protocoloDoItem(itemId: String?): String? =
    itemId?.takeIf { it.startsWith(ITEM_PROTOCOLO) }?.removePrefix(ITEM_PROTOCOLO)
