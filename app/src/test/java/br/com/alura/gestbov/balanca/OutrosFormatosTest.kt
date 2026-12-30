package br.com.alura.gestbov.balanca

import br.com.alura.gestbov.bastao.LeitorLinhas
import br.com.alura.gestbov.bastao.extrairCodigoRfid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Bastões e balanças de outras marcas: aceitar mais, sem nunca trocar um número por outro. */
class OutrosFormatosTest {

    private fun peso(linha: String) = InterpretadorPeso().ler(linha)?.kg

    @Test
    fun pesosAceitos() {
        for (l in listOf(
            "350.0kg(00)", "350.0kg", "350 kg", "  350,0 KG ", "+350.0 kg", "000350 kg",
            "ST,GS,+  350.0 kg", "US,NT,+000350.0kg", "S S     350.0 kg", "350.0 kg G",
            "PB: 350,0 kg", "Peso=350.0kg", "30/12/2026 09:20 350.0 kg", "\u0002350.0 kg", "350.0", "ST,+ 350.0"
        )) assertEquals(l, 350.0, peso(l) ?: -1.0, 0.0)
        assertEquals(-2.5, peso("- 2.5 kg")!!, 0.0)
    }

    @Test
    fun pesosRecusados() {
        for (l in listOf(
            "", "kg", "350", "3500", "003500", // sem vírgula e sem unidade: pode ser 10 vezes mais
            "770.0 lb", "350.0 kgf", "0.35 t", "1.250 kg", "1.250,5 kg", "63 40.0kg",
            "ST,TR,+  20.0 kg", "T 20.0 kg", "TARA 20.0 kg", "OL,GS,+  350.0 kg", // tara e sobrecarga
            "PB 350.0 kg T 20.0 kg PL 330.0 kg", "12 350.0 kg", "BRINCO 24 350.0 kg",
            "09:20:31", "30/12/2026", "982000476402432", "350.0.1", "12.5V"
        )) assertNull(l, peso(l))
    }

    @Test
    fun km3NaoMudaDepoisDaPrimeiraLinha() {
        val i = InterpretadorPeso()
        assertEquals(350.0, i.ler("   350.0kg(00)")!!.kg, 0.0)
        assertNull(i.ler("35.0kg"))
        assertNull(i.ler("35.0"))
        assertEquals(351.0, i.ler("351.0kg(00)")!!.kg, 0.0)
        i.limpar()
        assertEquals(35.0, i.ler("35.0")!!.kg, 0.0) // outra balança
    }

    @Test
    fun quemEscreveKgNaoAceitaNumeroSolto() {
        val i = InterpretadorPeso()
        i.ler("350.0 kg")
        assertNull(i.ler("24.5"))
        assertEquals(352.0, i.ler("352.0 kg")!!.kg, 0.0)
    }

    @Test
    fun mensagemComComecoEFim() {
        val linhas = LeitorLinhas().alimentar("\u0002350.0 kg\u0003\u0002351.0 kg\u0003\r\n".toByteArray())
        assertEquals(listOf("350.0 kg", "351.0 kg"), linhas)
    }

    @Test
    fun chipsAceitos() {
        for (l in listOf(
            "982000476402432", "982 000476402432", "LA 982 000476402432", "LA982000476402432",
            "982000476402432 30/12/2026 09:20:31", "2026-12-30,09:20:31,982000476402432", "12,982000476402432,1",
            "001 982 000476402432", "982 000 476 402 432 A", "\u0002982000476402432", "982000476402432;982000476402432"
        )) assertEquals(l, "982000476402432", extrairCodigoRfid(l))
        assertEquals("076000000000001", extrairCodigoRfid("BR 076 000000000001"))
    }

    @Test
    fun chipsRecusados() {
        for (l in listOf(
            "7982000476402432A", "20261230092000 A", "SN 123456789012345", // série, não é chip
            "982000476402432 982000476402419", // dois animais na mesma linha
            "982 30/12/2026 000476402432", "A0000098200047640", "MENU 1 2 3"
        )) assertNull(l, extrairCodigoRfid(l))
    }
}
