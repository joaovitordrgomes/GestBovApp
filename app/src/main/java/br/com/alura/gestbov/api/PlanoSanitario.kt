package br.com.alura.gestbov.api

import com.google.gson.JsonElement
import com.google.gson.JsonObject

/*
 * Plano escolhido no cadastro. Enquanto a base não tiver a rota GET /planos-sanitarios (404), o
 * campo não aparece. O acompanhamento de cada animal é por protocolo: ver ProtocoloAnimal.kt.
 */

/** Um plano da fazenda, para escolher no cadastro. */
data class PlanoResumo(val id: String, val nome: String, val etapas: Int = 0)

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

/** GET /planos-sanitarios: só os ativos, com id e nome, em ordem alfabética. */
fun JsonElement.paraPlanos(): List<PlanoResumo> = lista("items", "itens", "planos", "data")
    .filter { it.txt("ativo") != "false" }
    .mapNotNull { o ->
        val id = o.txt("id") ?: return@mapNotNull null
        val nome = o.txt("nome") ?: return@mapNotNull null
        PlanoResumo(id, nome, o.get("etapas").lista().size)
    }
    .sortedBy { it.nome.lowercase() }
