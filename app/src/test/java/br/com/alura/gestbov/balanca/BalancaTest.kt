package br.com.alura.gestbov.balanca

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserBalancaTest {

    @Test
    fun linhaReal_doKM3() {
        val l = extrairPesoBalanca("6340.0kg(00)")
        assertNotNull(l)
        assertEquals(6340.0, l!!.kg, 0.0)
        assertEquals("00", l.status)
    }

    @Test
    fun aceitaVirgula_espacosEMaiusculas() {
        val l = extrairPesoBalanca("  412,5 KG (00) ")
        assertEquals(412.5, l!!.kg, 0.0)
    }

    @Test
    fun lixoNaoViraPeso() {
        assertNull(extrairPesoBalanca(""))
        assertNull(extrairPesoBalanca("abc"))
        assertNull(extrairPesoBalanca("6340.0"))
        assertNull(extrairPesoBalanca("6340.0kg"))      // linha cortada
        assertNull(extrairPesoBalanca("kg(00)"))
        assertNull(extrairPesoBalanca("63 40.0kg(00)")) // dígitos separados
    }
}

class FiltroEstabilidadeTest {

    private var t = 0L
    private fun filtro() = FiltroEstabilidade(agora = { t })

    /** Manda [kg] a cada 100 ms até [ateMs]; devolve o primeiro peso estável (ou null). */
    private fun FiltroEstabilidade.alimentarAte(ateMs: Long, kg: (Long) -> Double): Double? {
        var achado: Double? = null
        while (t <= ateMs) {
            val r = alimentar(kg(t))
            if (r != null && achado == null) achado = r
            t += 100
        }
        return achado
    }

    @Test
    fun pesoParado_travaDepoisDeUmSegundo() {
        val f = filtro()
        assertNull(f.alimentarAte(900) { 312.0 })      // ainda não deu 1 s
        assertFalse(f.travado)
        assertEquals(312.0, f.alimentarAte(1_500) { 312.0 }!!, 0.0)
        assertTrue(f.travado)
    }

    @Test
    fun oscilacaoDoEquipamentoSemCelula_nuncaTrava() {
        val f = filtro()
        // 6410 <-> 6420 por 10 s, como na balança sem célula
        assertNull(f.alimentarAte(10_000) { if ((it / 100) % 2 == 0L) 6410.0 else 6420.0 })
        assertFalse(f.travado)
    }

    @Test
    fun mesmoAnimalEmCima_naoRepete() {
        val f = filtro()
        f.alimentarAte(1_500) { 312.0 }
        assertNull(f.alimentarAte(6_000) { 312.2 })
    }

    @Test
    fun animalSai_eOutroEntra_travaDeNovo() {
        val f = filtro()
        f.alimentarAte(1_500) { 312.0 }
        t = 2_000
        f.alimentarAte(2_500) { 0.0 }                  // balança vazia destrava
        assertFalse(f.travado)
        t = 3_000
        assertEquals(455.0, f.alimentarAte(4_500) { 455.0 }!!, 0.0)
    }

    @Test
    fun abaixoDoPesoMinimo_nuncaTrava() {
        val f = filtro()
        assertNull(f.alimentarAte(5_000) { 5.0 })
    }

    @Test
    fun animalSeMexendo_pesoSaiPertoDoCerto() {
        val f = filtro()
        // 2 s balançando ±5 kg, depois assenta em 300
        val r = f.alimentarAte(5_000) { if (it < 2_000) 300.0 + (if ((it / 100) % 2 == 0L) 5 else -5) else 300.0 }
        assertEquals(300.0, r!!, 1.0)
    }

    @Test
    fun boiVivoOscilandoDeUmEmUmKg_travaMesmoAssim() {
        // KM-3 com células: 348/349/348/350 com o animal parado "mais ou menos" (o caso do campo)
        val f = filtro()
        val r = f.alimentarAte(3_000) { listOf(348.0, 349.0, 348.0, 350.0)[((it / 100) % 4).toInt()] }
        assertNotNull(r)
        assertEquals(348.8, r!!, 0.6)
    }

    @Test
    fun animalQueNaoPara_pegaAMediaEmDoisSegundos() {
        // ±6 kg num animal de 350 kg: nunca firma, mas o peso não pode ficar bloqueado
        val f = filtro()
        assertNull(f.alimentarAte(1_900) { if ((it / 100) % 2 == 0L) 344.0 else 356.0 })
        assertEquals(350.0, f.alimentarAte(2_100) { if ((it / 100) % 2 == 0L) 344.0 else 356.0 }!!, 1.0)
        assertTrue(f.travado)
    }

    @Test
    fun animalSubindoNaBalanca_naoPegaMeioPeso() {
        // sobe de 0 a 360 kg em 3 s e para
        val f = filtro()
        val r = f.alimentarAte(6_000) { if (it < 3_000) it * 0.12 else 360.0 }
        assertEquals(360.0, r!!, 3.6) // 1%: a folga de quando firma
    }

    @Test
    fun balancoForte_naoBloqueiaParaSempre() {
        val f = filtro()
        assertNotNull(f.alimentarAte(4_500) { if ((it / 100) % 2 == 0L) 335.0 else 365.0 })
    }

    @Test
    fun toleranciaAcompanhaOPeso() {
        val f = filtro()
        assertEquals(1.0, f.toleranciaPara(40.0), 0.0)    // bezerro: o mínimo
        assertEquals(3.5, f.toleranciaPara(350.0), 1e-9)  // 1%
        assertEquals(4.0, f.toleranciaPara(900.0), 0.0)   // touro: o teto
    }
}
