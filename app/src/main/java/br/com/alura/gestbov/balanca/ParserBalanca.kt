package br.com.alura.gestbov.balanca

import br.com.alura.gestbov.bastao.semControle
import br.com.alura.gestbov.bastao.semDataHora

/**
 * Uma linha do KM-3 Plus, já interpretada. [status] é o "(00)" que a balança manda
 * depois do peso: guardado como veio, sem interpretar (ainda não se sabe o que significa).
 */
data class LeituraBalanca(val kg: Double, val status: String)

// "6340.0kg(00)": número, "kg", e o status entre parênteses. Aceita vírgula decimal,
// espaços e maiúsculas por garantia ("6340,5 KG (00)").
private val FORMATO = Regex(
    """^(-?\d{1,6}(?:[.,]\d{1,3})?)\s*kg\s*\(([^)]*)\)$""",
    RegexOption.IGNORE_CASE
)

/**
 * Camada 2 da balança — validação. Recebe uma linha completa (vinda do [br.com.alura.gestbov.bastao.LeitorLinhas],
 * que serve igual: a balança também manda um fluxo de bytes terminado em \r/\n)
 * e devolve o peso, ou null se a linha não for uma leitura (lixo, menu, linha cortada).
 *
 * Não limita o peso máximo: isso é regra do app (PESO_MAXIMO_KG), não do protocolo.
 */
fun extrairPesoBalanca(linha: String): LeituraBalanca? {
    val m = FORMATO.matchEntire(linha.trim()) ?: return null
    val kg = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
    return LeituraBalanca(kg, m.groupValues[2].trim())
}

/** Do mais confiável para o menos. */
private enum class FormatoPeso { KM3, COM_KG, SO_NUMERO }

// O que pode vir junto do peso sem mudar o que ele é: estável/instável, bruto, líquido.
// Tara (T, TR, TARA) e sobrecarga (OL) ficam DE FORA de propósito: não são o peso do boi.
private val PALAVRAS_DO_PESO = setOf(
    "ST", "US", "S", "SD", "D", "GS", "G", "B", "PB", "BRUTO", "GROSS",
    "NT", "N", "L", "PL", "LIQ", "LIQUIDO", "LÍQUIDO", "NET", "PESO", "W"
)
private val ENTRE_PALAVRAS = Regex("""[\s,;:=]+""")
private val PESO_COM_KG = Regex("""^(.*?)([+-]?)\s*(\d{1,6}(?:[.,]\d{1,2})?)\s*kgs?(?![a-z])(.*)$""", RegexOption.IGNORE_CASE)
private val PESO_SO_NUMERO = Regex("""^(.*?)([+-]?)\s*(\d{1,4}[.,]\d{1,2})$""")
private val STATUS_ENTRE_PARENTESES = Regex("""\([^)]*\)""")

private fun soPalavrasDoPeso(texto: String): Boolean =
    texto.replace(STATUS_ENTRE_PARENTESES, " ").split(ENTRE_PALAVRAS)
        .all { it.isEmpty() || it.uppercase() in PALAVRAS_DO_PESO }

private fun numero(sinal: String, digitos: String): Double? =
    (sinal + digitos.replace(',', '.')).toDoubleOrNull()

/** "ST,GS,+  350.0 kg", "350 kg", "PB: 350,5 kg". Um peso só na linha, escrito com kg. */
private fun pesoComKg(linha: String): LeituraBalanca? {
    if (Regex("kg", RegexOption.IGNORE_CASE).findAll(linha).count() != 1) return null
    val m = PESO_COM_KG.matchEntire(linha) ?: return null
    val (antes, sinal, digitos, depois) = m.destructured
    if (!soPalavrasDoPeso(antes) || !soPalavrasDoPeso(depois)) return null
    return numero(sinal, digitos)?.let { LeituraBalanca(it, (antes + depois).trim()) }
}

/**
 * "350.5", sem dizer a unidade. Só com vírgula ou ponto: "3500" pode ser 3500 kg ou 350,0 kg,
 * e gravar o boi com dez vezes o peso é pior do que não ler.
 */
private fun pesoSoNumero(linha: String): LeituraBalanca? {
    val m = PESO_SO_NUMERO.matchEntire(linha) ?: return null
    val (antes, sinal, digitos) = m.destructured
    if (!soPalavrasDoPeso(antes)) return null
    return numero(sinal, digitos)?.let { LeituraBalanca(it, antes.trim()) }
}

/**
 * Lê o peso de balanças de várias marcas. Guarda o melhor formato que já chegou nesta conexão e
 * daí em diante só aceita ele: na KM-3, depois da primeira linha completa, nada muda em relação
 * a [extrairPesoBalanca]; numa que escreve "kg", um número solto (hora, contador) não vira peso.
 */
class InterpretadorPeso {
    private var formato: FormatoPeso? = null

    fun ler(linha: String): LeituraBalanca? {
        extrairPesoBalanca(linha)?.let { formato = FormatoPeso.KM3; return it }
        if (formato == FormatoPeso.KM3) return null
        val limpa = semDataHora(semControle(linha)).trim(' ', ',', ';')
        pesoComKg(limpa)?.let { formato = FormatoPeso.COM_KG; return it }
        if (formato == FormatoPeso.COM_KG) return null
        return pesoSoNumero(limpa)?.also { formato = FormatoPeso.SO_NUMERO }
    }

    /** Ao reconectar: pode ser outra balança. */
    fun limpar() {
        formato = null
    }
}
