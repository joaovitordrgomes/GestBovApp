package br.com.alura.gestbov.data

/**
 * Vincular um chip (RFID) a um brinco visual, nas duas ordens: passa o bastão e depois diz o
 * brinco, ou escolhe o brinco e depois passa o bastão. Aqui só a regra, sem tela.
 */
sealed class SituacaoVinculo {
    /** Falta o chip, o brinco, ou os dois. */
    object Incompleto : SituacaoVinculo()
    /** Chip livre e o animal sem chip: é só vincular. */
    object Livre : SituacaoVinculo()
    /** Chip livre, mas o animal já tem outro chip: vincular troca o antigo. */
    data class Troca(val chipAntigo: String) : SituacaoVinculo()
    /** Este chip já é deste animal: nada a fazer. */
    object JaVinculado : SituacaoVinculo()
    /** O chip já é de outro animal: não deixa (a base recusaria RFID repetido). */
    data class DeOutro(val brinco: String) : SituacaoVinculo()
    /** Não tem os 15 dígitos do brinco eletrônico (ISO 11784): a base recusaria. */
    object ChipInvalido : SituacaoVinculo()
}

/** Dígitos do chip como o leitor gera (15). */
const val DIGITOS_RFID = 15

/** Tira espaços, pontos e traços (a base faz o mesmo): "982 000.123-456789" -> "982000123456789". */
fun normalizarChip(bruto: String): String = bruto.trim().replace(Regex("[\\s.\\-]"), "")

fun chipValido(chip: String): Boolean = Regex("\\d{$DIGITOS_RFID}").matches(normalizarChip(chip))

/** Dono do chip no rebanho (só pelo RFID: o bastão lê o chip, não o brinco visual). */
fun donoDoChip(rebanho: List<Animal>, rfid: String): Animal? {
    val c = normalizarChip(rfid)
    if (c.isEmpty()) return null
    return rebanho.firstOrNull { a -> a.rfid?.let { normalizarChip(it) }.equals(c, ignoreCase = true) }
}

/** Animal pelo brinco visual (com ou sem zeros na frente: "0422" acha "422"). */
fun animalPeloBrinco(rebanho: List<Animal>, brinco: String): Animal? {
    val b = brinco.trim()
    if (b.isEmpty()) return null
    return rebanho.firstOrNull { it.brinco.trim().equals(b, ignoreCase = true) }
        ?: b.trimStart('0').takeIf { it.isNotEmpty() && it.all(Char::isDigit) }?.let { semZero ->
            rebanho.firstOrNull { it.brinco.trim().trimStart('0') == semZero }
        }
}

fun avaliarVinculo(rebanho: List<Animal>, rfid: String?, animal: Animal?): SituacaoVinculo {
    val chip = normalizarChip(rfid.orEmpty())
    if (chip.isEmpty() || animal == null) return SituacaoVinculo.Incompleto
    val atual = normalizarChip(animal.rfid.orEmpty())
    if (atual.equals(chip, ignoreCase = true)) return SituacaoVinculo.JaVinculado
    val dono = donoDoChip(rebanho, chip)
    if (dono != null && dono.id != animal.id) return SituacaoVinculo.DeOutro(dono.brinco)
    if (!chipValido(chip)) return SituacaoVinculo.ChipInvalido
    return if (atual.isEmpty()) SituacaoVinculo.Livre else SituacaoVinculo.Troca(animal.rfid!!.trim())
}
