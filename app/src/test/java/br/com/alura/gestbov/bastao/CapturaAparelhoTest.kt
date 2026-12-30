package br.com.alura.gestbov.bastao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CapturaAparelhoTest {
    private var t = 1_000L

    private fun captura(tipo: TipoAparelho) = CapturaAparelho(tipo) { t }.apply { ligar() }
    private fun CapturaAparelho.manda(s: String) =
        s.toByteArray(Charsets.ISO_8859_1).let { receber(it, it.size) }

    private fun CapturaAparelho.ver(tipo: TipoAparelho) =
        diagnosticar(tipo, StatusBastao.CONECTADO, recebido.value, desde = 0, agora = t)

    @Test
    fun aparelhosDeHojeFuncionam() {
        val b = captura(TipoAparelho.BASTAO)
        b.manda("98200047"); b.manda("6402432\r\n")
        assertEquals("982000476402432", b.recebido.value.trechos.single().entendido)
        assertEquals(Resultado.FUNCIONA, b.ver(TipoAparelho.BASTAO).resultado)

        val k = captura(TipoAparelho.BALANCA)
        repeat(5) { k.manda("350.5kg(00)\r\n") }
        val linha = k.recebido.value.trechos.single()
        assertEquals(5, linha.vezes)
        assertEquals("350,5 kg", linha.entendido)
        assertEquals(Resultado.FUNCIONA, k.ver(TipoAparelho.BALANCA).resultado)
    }

    @Test
    fun primeiraLinhaCortadaNaoAtrapalha() {
        val k = captura(TipoAparelho.BALANCA)
        k.manda("g(00)\r\n"); repeat(3) { k.manda("350.0kg(00)\r\n") }
        assertEquals(Resultado.FUNCIONA, k.ver(TipoAparelho.BALANCA).resultado)
    }

    @Test
    fun outraMarcaNaoEntendidaExplicaOMotivo() {
        val k = captura(TipoAparelho.BALANCA)
        k.manda("ST,TR,+  20.0 kg\r\n")
        k.ver(TipoAparelho.BALANCA).let {
            assertEquals(Resultado.NAO_ENTENDEU, it.resultado)
            assertTrue(it.explicacao, "outro jeito" in it.explicacao)
        }
        val b = captura(TipoAparelho.BASTAO)
        b.manda("7982000476402432A\r\n")
        assertTrue("outra coisa junto" in b.ver(TipoAparelho.BASTAO).explicacao)
    }

    @Test
    fun outrasMarcasEntendidas() {
        val k = captura(TipoAparelho.BALANCA)
        repeat(3) { k.manda("\u0002ST,GS,+  350.0 kg\u0003") }
        assertEquals("<02>ST,GS,+  350.0 kg<03>", k.recebido.value.trechos.single().texto)
        assertEquals(Resultado.FUNCIONA, k.ver(TipoAparelho.BALANCA).resultado)
        val b = captura(TipoAparelho.BASTAO)
        b.manda("LA 982 000476402432 30/12/2026 09:20:31\r\n")
        assertEquals("982000476402432", b.recebido.value.trechos.single().entendido)
    }

    @Test
    fun librasESemVirgulaExplicam() {
        val k = captura(TipoAparelho.BALANCA)
        k.manda("770.0 lb\r\n")
        assertTrue("libras" in k.ver(TipoAparelho.BALANCA).explicacao)
        k.limpar(); k.manda("003500\r\n")
        assertTrue("sem vírgula" in k.ver(TipoAparelho.BALANCA).explicacao)
    }

    @Test
    fun semFimDeLinhaAparece() {
        val k = captura(TipoAparelho.BALANCA)
        k.manda("350.0kg(00)")
        assertEquals("350.0kg(00)", k.recebido.value.sobra)
        assertTrue("onde termina" in k.ver(TipoAparelho.BALANCA).explicacao)
        repeat(30) { k.manda("350.0kg(00)") } // não cresce sem limite
        assertTrue(k.recebido.value.sobra.length < 120)
        assertNull(k.recebido.value.trechos.first().entendido)
    }

    @Test
    fun codigoDeMaquinaViraTextoLegivel() {
        val k = captura(TipoAparelho.BALANCA)
        k.manda("\u0002\u0010\u00ff\u0001\r\n")
        assertEquals("<02><10><FF><01>", k.recebido.value.trechos.single().texto)
        assertTrue("código de máquina" in k.ver(TipoAparelho.BALANCA).explicacao)
    }

    @Test
    fun balancaQueMandaUmaVezSoAvisa() {
        val k = captura(TipoAparelho.BALANCA)
        k.manda("350.0kg(00)\r\n")
        t += 5_000
        assertEquals(Resultado.ATENCAO, k.ver(TipoAparelho.BALANCA).resultado)
    }

    @Test
    fun conectadoSemMandarNada() {
        val k = captura(TipoAparelho.BALANCA)
        assertEquals(Resultado.ESPERANDO, k.ver(TipoAparelho.BALANCA).resultado)
        t = 20_000
        assertEquals("Conectou, mas não chegou nada", k.ver(TipoAparelho.BALANCA).titulo)
        assertEquals(
            Resultado.NAO_ENTENDEU,
            diagnosticar(TipoAparelho.BALANCA, StatusBastao.RECONECTANDO, k.recebido.value, 0, t, soBle = true).resultado
        )
    }

    @Test
    fun linhaCompridaDemaisNaoContaComoEntendida() {
        // o leitor normal joga fora acima de 64: aqui não pode dizer que funciona
        val b = captura(TipoAparelho.BASTAO)
        b.manda("982000476402432" + " ".repeat(60) + "\r\n")
        assertNull(b.recebido.value.trechos.single().entendido)
    }

    @Test
    fun desligadaNaoGuardaNada() {
        val b = captura(TipoAparelho.BASTAO)
        b.desligar(); b.manda("982000476402432\r\n")
        assertNull(b.recebido.value.ultimoEm)
    }

    @Test
    fun textoParaOSuporte() {
        val k = captura(TipoAparelho.BALANCA)
        repeat(2) { k.manda("350 lb\r\n") }
        val texto = textoDoTeste(
            TipoAparelho.BALANCA, "XYZ", k.ver(TipoAparelho.BALANCA), k.recebido.value, "Teste", "1.0"
        ) { "09:00:00" }
        assertTrue(texto, "09:00:00 \"350 lb\" x2 -> não entendeu" in texto)
        assertTrue("Aparelho: XYZ" in texto)
    }
}
