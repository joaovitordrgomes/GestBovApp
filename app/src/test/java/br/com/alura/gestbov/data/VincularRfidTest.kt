package br.com.alura.gestbov.data

import org.junit.Assert.assertEquals
import org.junit.Test

class VincularRfidTest {
    private fun animal(id: Long, brinco: String, rfid: String? = null) =
        Animal(id = id, fazendaId = "f", brinco = brinco, raca = "Nelore", sexo = Sexo.MACHO, categoria = "Boi", lote = "Engorda", rfid = rfid)

    private val rebanho = listOf(
        animal(1, "422"),
        animal(2, "300", rfid = "982000000000111"),
        animal(3, "0045", rfid = "982000000000222")
    )

    @Test fun chipLivreEmAnimalSemChip() =
        assertEquals(SituacaoVinculo.Livre, avaliarVinculo(rebanho, "982000000000999", rebanho[0]))

    @Test fun chipLivreEmAnimalComChipViraTroca() =
        assertEquals(SituacaoVinculo.Troca("982000000000111"), avaliarVinculo(rebanho, "982000000000999", rebanho[1]))

    @Test fun chipDeOutroNaoDeixa() =
        assertEquals(SituacaoVinculo.DeOutro("300"), avaliarVinculo(rebanho, " 982000000000111 ", rebanho[0]))

    @Test fun mesmoChipJaVinculado() =
        assertEquals(SituacaoVinculo.JaVinculado, avaliarVinculo(rebanho, "982000000000111", rebanho[1]))

    @Test fun faltaUmDosDois() {
        assertEquals(SituacaoVinculo.Incompleto, avaliarVinculo(rebanho, null, rebanho[0]))
        assertEquals(SituacaoVinculo.Incompleto, avaliarVinculo(rebanho, "982000000000999", null))
        assertEquals(SituacaoVinculo.Incompleto, avaliarVinculo(rebanho, "  ", rebanho[0]))
    }

    @Test fun brincoComOuSemZero() {
        assertEquals(3L, animalPeloBrinco(rebanho, "45")?.id)
        assertEquals(1L, animalPeloBrinco(rebanho, "0422")?.id)
        assertEquals(null, animalPeloBrinco(rebanho, "999"))
    }

    @Test fun donoSoPeloChip() {
        assertEquals(2L, donoDoChip(rebanho, "982000000000111")?.id)
        // o bastão lê chip: um número igual a um brinco visual não acha o animal
        assertEquals(null, donoDoChip(rebanho, "422"))
    }

    @Test fun chipSemOs15DigitosNaoDeixa() =
        assertEquals(SituacaoVinculo.ChipInvalido, avaliarVinculo(rebanho, "12345", rebanho[0]))

    @Test fun chipComEspacosEPontos() {
        assertEquals(SituacaoVinculo.Livre, avaliarVinculo(rebanho, "982 000.000-000999", rebanho[0]))
        assertEquals(2L, donoDoChip(rebanho, "982 000 000 000 111")?.id)
    }
}
