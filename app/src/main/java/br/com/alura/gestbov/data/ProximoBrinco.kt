package br.com.alura.gestbov.data

/**
 * Brinco sugerido no cadastro: o maior brinco só de números da base + 1.
 *
 * Vale o maior da base (o que veio na sincronização), não o último cadastrado neste celular.
 * Brinco com letra (ex.: "A12") não entra na conta. Zeros à esquerda são mantidos quando o
 * maior brinco os usa ("0097" -> "0098"). Sem nenhum brinco numérico, sugere "1".
 */
fun proximoBrinco(brincos: Iterable<String>): String {
    var maior: Long = -1
    var largura = 0
    for (b in brincos) {
        val t = b.trim()
        if (t.isEmpty() || t.length > 18 || !t.all { it.isDigit() }) continue
        val n = t.toLongOrNull() ?: continue
        if (n > maior || (n == maior && t.length > largura)) {
            maior = n
            largura = t.length
        }
    }
    if (maior < 0) return "1"
    val proximo = (maior + 1).toString()
    return if (proximo.length < largura) proximo.padStart(largura, '0') else proximo
}

/** Idade padrão no cadastro (meses). O peão pode trocar. */
const val IDADE_PADRAO_MESES = 12
