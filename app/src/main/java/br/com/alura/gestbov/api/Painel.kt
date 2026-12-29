package br.com.alura.gestbov.api

import com.google.gson.annotations.SerializedName

/**
 * GET /dashboard: indicadores do período. null = a base não teve como calcular (nunca é zero
 * inventado). Os valores em R$ vêm null para quem não vê o financeiro ([financeiroVisivel]).
 */
data class PainelDto(
    val periodo: String? = null,
    val de: String? = null,
    val ate: String? = null,
    /** kg de peso vivo por @ (parâmetro da fazenda, 30 no padrão). */
    @SerializedName("kg_arroba") val kgArroba: Double? = null,
    @SerializedName("preco_arroba") val precoArroba: Double? = null,
    @SerializedName("total_animais") val totalAnimais: Int? = null,
    @SerializedName("gmd_medio") val gmdMedio: Double? = null,
    @SerializedName("animais_com_gmd") val animaisComGmd: Int? = null,
    @SerializedName("gmd_mensal") val gmdMensal: List<GmdMesDto>? = null,
    @SerializedName("ganho_kg") val ganhoKg: Double? = null,
    val arrobas: Double? = null,
    @SerializedName("financeiro_visivel") val financeiroVisivel: Boolean? = null,
    val receita: Double? = null,
    val custo: Double? = null,
    val resultado: Double? = null,
    @SerializedName("receita_custo_mensal") val receitaCustoMensal: List<ReceitaCustoMesDto>? = null
)

/** [mes] = AAAA-MM. */
data class GmdMesDto(val mes: String? = null, val gmd: Double? = null)

data class ReceitaCustoMesDto(
    val mes: String? = null,
    val receita: Double? = null,
    val custo: Double? = null
)

data class AnimaisContasResposta(
    val items: List<AnimalContasDto>? = null,
    val total: Int? = null
)

/** Os campos de GET /animais que entram nas contas do lote (docs/animals.md do backend). */
data class AnimalContasDto(
    val id: String? = null,
    val brinco: String? = null,
    /** ativo | vendido | morto | descartado | transferido */
    val status: String? = null,
    @SerializedName("lote_id") val loteId: String? = null,
    @SerializedName("lote_nome") val loteNome: String? = null,
    @SerializedName("compra_id") val compraId: String? = null,
    @SerializedName("data_entrada") val dataEntrada: String? = null,
    @SerializedName("data_saida") val dataSaida: String? = null,
    @SerializedName("peso_entrada") val pesoEntrada: Double? = null,
    /** O peso de entrada ou, sem ele, a média da carga comprada. */
    @SerializedName("peso_compra") val pesoCompra: Double? = null,
    @SerializedName("peso_atual") val pesoAtual: Double? = null,
    /** null = nunca foi pesado depois de chegar. */
    @SerializedName("primeiro_peso") val primeiroPeso: Double? = null,
    @SerializedName("gmd_total") val gmdTotal: Double? = null,
    /** Preço + comissões + frete rateado, ou o valor de compra digitado. */
    @SerializedName("custo_total") val custoTotal: Double? = null,
    /** [custoTotal] + remédios e vacinas aplicados. */
    @SerializedName("custo_direto") val custoDireto: Double? = null,
    @SerializedName("custo_direto_incompleto") val custoIncompleto: Boolean? = null,
    /** Já sem frete e comissão da venda. */
    @SerializedName("valor_venda") val valorVenda: Double? = null
)
