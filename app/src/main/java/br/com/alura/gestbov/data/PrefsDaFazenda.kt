package br.com.alura.gestbov.data

import android.content.Context
import android.content.SharedPreferences

/**
 * O que o celular lembra para agilizar o serviço (último estágio, manejo aberto...), um arquivo
 * por FAZENDA. Antes era um só para o aparelho: quem entrava com outra conta via, e gravava na
 * base, o estágio da fazenda anterior.
 *
 * Dado de fazenda nunca vai em getSharedPreferences direto: ou passa por aqui, ou leva o id da
 * fazenda na chave. Fora daqui só fica o que é do aparelho (letra, bastão, balança).
 */
object PrefsDaFazenda {
    const val CADASTRO = "gestbov_cadastro"
    const val MANEJO = "gestbov_manejo"
    const val ULTIMOS = "gestbov_ultimos_usados"
    const val OPERACOES = "gestbov_operacoes_ativas"
    private val TODOS = listOf(CADASTRO, MANEJO, ULTIMOS, OPERACOES)

    /** Fazenda da conta aberta. O ViewModel troca ANTES de publicar a sessão nova. */
    @Volatile
    var atual: String? = null

    fun nomeDoArquivo(base: String, fazendaId: String?): String =
        base + "_" + (fazendaId?.filter { it.isLetterOrDigit() || it == '-' }?.ifEmpty { null } ?: "sem_conta")

    fun abrir(ctx: Context, base: String, fazendaId: String? = atual): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(nomeDoArquivo(base, fazendaId), Context.MODE_PRIVATE)

    /** Saiu da conta: some do celular o que era desta fazenda. */
    fun apagar(ctx: Context, fazendaId: String) {
        TODOS.forEach { abrir(ctx, it, fazendaId).edit().clear().commit() }
    }

    /**
     * Uma vez, na atualização do app: o manejo aberto do arquivo antigo passa para a fazenda [dona]
     * (null = não dá para saber de quem é). Os "últimos usados" antigos podem estar misturados: somem.
     */
    fun adotarAntigos(ctx: Context, dona: String?) {
        for (base in TODOS) {
            val antigo = ctx.applicationContext.getSharedPreferences(base, Context.MODE_PRIVATE)
            if (antigo.all.isEmpty()) continue
            if (dona != null && (base == MANEJO || base == OPERACOES)) {
                val novo = abrir(ctx, base, dona)
                if (novo.all.isEmpty()) novo.edit().apply {
                    antigo.all.forEach { (k, v) ->
                        when (v) {
                            is String -> putString(k, v)
                            is Int -> putInt(k, v)
                            is Set<*> -> putStringSet(k, v.filterIsInstance<String>().toSet())
                        }
                    }
                }.commit()
            }
            antigo.edit().clear().commit()
        }
    }
}

/** O nome lembrado, se ele existe na [lista] desta fazenda; senão vazio (o envio criaria na base). */
fun lembradoNaFazenda(lembrado: String?, lista: List<String>): String {
    val alvo = lembrado?.trim().orEmpty()
    if (alvo.isEmpty()) return ""
    return lista.firstOrNull { it.trim().equals(alvo, ignoreCase = true) }?.trim().orEmpty()
}
