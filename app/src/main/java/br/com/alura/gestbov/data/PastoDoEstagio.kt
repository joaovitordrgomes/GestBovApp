package br.com.alura.gestbov.data

/*
 * Na base, o animal que está num lote com pasto fica SEMPRE no pasto do lote: mandar só o pasto
 * é aceito e ignorado, e na sincronização o animal voltava para o pasto antigo sem ninguém saber.
 * Trocar de pasto, então, é ir para o lote do mesmo estágio que fica naquele pasto (os "irmãos",
 * "Recria · P1" e "Recria · P2", com o mesmo número). Kotlin puro (ver PastoDoEstagioTest).
 */

/** Um lote da base: o número do estágio e o pasto em que ele fica (null = não tem). */
data class VinculoPasto(val lote: String, val numero: Int?, val pasto: String?)

sealed interface DestinoNaBase {
    /**
     * [lote]/[pasto] = como o animal vai ficar (null = não muda). [pastoAvulso] = o lote não tem
     * pasto (ou o animal não tem lote): só aí o pasto vai sozinho para a base.
     */
    data class Pode(val lote: String?, val pasto: String?, val pastoAvulso: Boolean) : DestinoNaBase

    /** O estágio não fica naquele pasto. */
    data class PastoDeOutroEstagio(val lote: String, val pasto: String) : DestinoNaBase {
        val motivo: String
            get() = "O pasto $pasto não é do ${rotuloEstagio(lote, minuscula = true)}. " +
                    "Escolha o estágio que fica nele, ou ligue o pasto ao estágio no site."
    }
}

private fun String?.limpo(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
private fun igual(a: String?, b: String?) = a.limpo().equals(b.limpo(), ignoreCase = true)

/** [lote]/[pasto] = o que a pessoa escolheu (vazio = não mudar). Lote que não está na lista passa como veio. */
fun resolverDestino(
    vinculos: List<VinculoPasto>, loteAtual: String?, lote: String?, pasto: String?
): DestinoNaBase {
    val novoLote = lote.limpo()
    val novoPasto = pasto.limpo()
    val nome = novoLote ?: loteAtual.limpo()
    val alvo = vinculos.firstOrNull { igual(it.lote, nome) }
        ?: return DestinoNaBase.Pode(novoLote, novoPasto, pastoAvulso = novoPasto != null)
    if (novoPasto == null) {
        return DestinoNaBase.Pode(novoLote, alvo.pasto.limpo().takeIf { novoLote != null }, pastoAvulso = false)
    }
    if (igual(alvo.pasto, novoPasto)) return DestinoNaBase.Pode(novoLote, novoPasto, pastoAvulso = false)
    val irmao = alvo.numero?.let { n -> vinculos.firstOrNull { it.numero == n && igual(it.pasto, novoPasto) } }
    return when {
        irmao != null -> DestinoNaBase.Pode(irmao.lote.trim(), novoPasto, pastoAvulso = false)
        alvo.pasto.limpo() == null -> DestinoNaBase.Pode(novoLote, novoPasto, pastoAvulso = true)
        else -> DestinoNaBase.PastoDeOutroEstagio(alvo.lote.trim(), novoPasto)
    }
}

/** Este pasto serve para os animais de todos estes lotes? */
fun pastoServe(vinculos: List<VinculoPasto>, lotes: Collection<String>, pasto: String): Boolean =
    lotes.all { resolverDestino(vinculos, it, null, pasto) is DestinoNaBase.Pode }
