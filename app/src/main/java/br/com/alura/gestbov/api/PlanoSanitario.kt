package br.com.alura.gestbov.api

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName

/*
 * Plano sanitário: o calendário da vida do animal (vacinas, vermífugo, tarefas, dieta).
 *
 * TUDO o que depende do formato da base está neste arquivo e nas rotas de GestBovApi.kt. Se o
 * backend mudar um nome de campo, é aqui que se acerta: as telas só conhecem as classes abaixo.
 * Enquanto a base não tiver a rota GET /planos-sanitarios (404), o app esconde a função inteira.
 */

// ==================================================================== o que as telas usam

/** Um plano da fazenda, para escolher no cadastro e na ficha. */
data class PlanoResumo(val id: String, val nome: String, val etapas: Int = 0)

/** Uma etapa do calendário de UM animal. */
data class EtapaAgenda(
    val id: String,
    val nome: String,
    /** null = tarefa sem produto (ex.: avaliar casco). */
    val itemId: String?,
    val itemNome: String?,
    val dose: Double?,
    val unidade: String?,
    /** yyyy-MM-dd. null = sem data (ou já terminou). */
    val proximaData: String?,
    val intervaloDias: Int?,
    val repeticoes: Int?,
    val feitas: Int,
    /** ativa | pausada | concluida | cancelada */
    val situacao: String,
    /** true = só deste animal (doença, bicheira); false = veio do plano. */
    val tratamento: Boolean,
    /** true = mudada só neste animal. */
    val ajustada: Boolean,
    val observacao: String?
) {
    val ativa: Boolean get() = situacao == "ativa"
    val temProduto: Boolean get() = itemId != null

    /**
     * Calculado no celular, e não lido da base: o calendário guardado para usar sem internet
     * continua certo no dia seguinte. [hoje] em yyyy-MM-dd (compara como texto).
     */
    fun prazo(hoje: String): PrazoEtapa = when {
        situacao == "pausada" -> PrazoEtapa.PAUSADA
        situacao == "concluida" -> PrazoEtapa.CONCLUIDA
        situacao != "ativa" -> PrazoEtapa.CANCELADA
        proximaData == null -> PrazoEtapa.SEM_DATA
        proximaData < hoje -> PrazoEtapa.ATRASADA
        proximaData == hoje -> PrazoEtapa.HOJE
        else -> PrazoEtapa.PROXIMA
    }
}

/** Na ordem em que aparecem na tela. */
enum class PrazoEtapa { ATRASADA, HOJE, PROXIMA, SEM_DATA, PAUSADA, CONCLUIDA, CANCELADA }

/** O plano de um animal. [planoNome] null = sem plano (pode ter tratamento mesmo assim). */
data class PlanoDoAnimal(
    val planoId: String?,
    val planoNome: String?,
    /** O que ele come agora: a exceção dele ou a dieta do estágio. */
    val dieta: String?,
    val dietaSoDele: Boolean,
    val etapas: List<EtapaAgenda>
)

/** Atrasadas primeiro, depois hoje, próximas... e as encerradas no fim. */
fun List<EtapaAgenda>.emOrdem(hoje: String): List<EtapaAgenda> =
    sortedWith(compareBy({ it.prazo(hoje).ordinal }, { it.proximaData ?: "9999" }, { it.nome.lowercase() }))

/** A etapa que uma aplicação de [itemId] pode cumprir: a ativa com esse produto que vence antes. */
fun List<EtapaAgenda>.doProduto(itemId: String?): EtapaAgenda? =
    if (itemId == null) null
    else filter { it.ativa && it.itemId == itemId }.minByOrNull { it.proximaData ?: "9999" }

// ==================================================================== o que vai para a base

/** POST /animais/{id}/plano. [substituir] = true encerra o plano atual e começa este. */
data class EscolherPlanoRequest(
    @SerializedName("plano_id") val planoId: String,
    val substituir: Boolean = false
)

/** PATCH /animais/{id}/agenda/{etapa} — null = não mexe. Muda só neste animal. */
data class AjustarEtapaRequest(
    val motivo: String,
    /** Próxima data (yyyy-MM-dd): adiantar ou adiar. */
    val data: String? = null,
    val dose: Double? = null,
    @SerializedName("intervalo_dias") val intervaloDias: Int? = null,
    /** ativa | pausada | cancelada */
    val situacao: String? = null
)

/** POST /animais/{id}/agenda — tratamento só deste animal; não mexe nas datas do plano. */
data class TratamentoRequest(
    val nome: String,
    val motivo: String,
    @SerializedName("item_id") val itemId: String?,
    val dose: Double?,
    val data: String,
    @SerializedName("intervalo_dias") val intervaloDias: Int? = null,
    val repeticoes: Int? = null
)

/** POST /animais/{id}/agenda/{etapa}/concluir — tarefa sem produto feita. */
data class ConcluirEtapaRequest(val data: String)

// ==================================================================== leitura (tolerante)

private fun JsonElement?.lista(vararg chaves: String): List<JsonObject> {
    if (this == null || isJsonNull) return emptyList()
    if (isJsonArray) return asJsonArray.filter { it.isJsonObject }.map { it.asJsonObject }
    if (isJsonObject) {
        for (chave in chaves) {
            val v = asJsonObject.get(chave)
            if (v != null && v.isJsonArray) return v.lista()
        }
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

private fun JsonObject.num(chave: String): Double? =
    txt(chave)?.replace(',', '.')?.toDoubleOrNull()

private fun JsonObject.sim(chave: String): Boolean = txt(chave) == "true"

private fun JsonObject.obj(chave: String): JsonObject? =
    get(chave)?.takeIf { it.isJsonObject }?.asJsonObject

/** GET /planos-sanitarios: só os ativos, com id e nome, em ordem alfabética. */
fun JsonElement.paraPlanos(): List<PlanoResumo> = lista("items", "itens", "planos", "data")
    .filter { it.txt("ativo") != "false" }
    .mapNotNull { o ->
        val id = o.txt("id") ?: return@mapNotNull null
        val nome = o.txt("nome") ?: return@mapNotNull null
        PlanoResumo(id, nome, o.get("etapas").lista().size)
    }
    .sortedBy { it.nome.lowercase() }

/** GET /animais/{id}/plano. */
fun JsonElement.paraPlanoDoAnimal(): PlanoDoAnimal {
    val raiz = if (isJsonObject) asJsonObject else JsonObject()
    val plano = raiz.obj("plano")
    val dieta = raiz.obj("dieta")
    return PlanoDoAnimal(
        planoId = plano?.txt("plano_id", "id"),
        planoNome = plano?.txt("nome"),
        dieta = dieta?.txt("vale", "excecao", "do_estagio"),
        dietaSoDele = dieta?.txt("excecao") != null,
        etapas = raiz.get("etapas").lista().mapNotNull { o ->
            val id = o.txt("id") ?: return@mapNotNull null
            EtapaAgenda(
                id = id,
                nome = o.txt("nome", "item_nome") ?: "Etapa",
                itemId = o.txt("item_id"),
                itemNome = o.txt("item_nome"),
                dose = o.num("dose"),
                unidade = o.txt("unidade_aplicacao", "unidade"),
                proximaData = o.txt("proxima_data")?.take(10),
                intervaloDias = o.num("intervalo_dias")?.toInt(),
                repeticoes = o.num("repeticoes")?.toInt(),
                feitas = o.num("feitas")?.toInt() ?: 0,
                situacao = o.txt("situacao")?.lowercase() ?: "ativa",
                tratamento = o.txt("origem") == "tratamento",
                ajustada = o.sim("ajustada"),
                observacao = o.txt("observacao")
            )
        }
    )
}
