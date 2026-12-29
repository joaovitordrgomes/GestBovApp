package br.com.alura.gestbov.ui

import br.com.alura.gestbov.bastao.EstadoBastao
import br.com.alura.gestbov.bastao.StatusBastao
import br.com.alura.gestbov.data.Animal
import br.com.alura.gestbov.data.Evento
import br.com.alura.gestbov.data.TipoEvento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Um assunto = um alerta, na ordem do que pede ação. */
class AlertasTest {

    private fun animal(id: Long) = Animal(
        id = id, remotoId = "r$id", brinco = "10$id", fazendaId = "f", raca = "Nelore",
        sexo = "macho", categoria = "Boi", lote = "Recria", criadoEm = 0
    )

    private val rebanho = (1L..4L).map(::animal)

    private fun montar(
        carencias: Map<String, String> = emptyMap(),
        erros: Map<Long, String> = emptyMap(),
        pendentesAnimais: Int = 0,
        mudancas: Int = 0,
        online: Boolean = true,
        erro: String? = null,
        bastaoFora: Boolean = false,
        balancaFora: Boolean = false,
        eventos: List<Evento> = emptyList()
    ) = montarAlertas(
        rebanho, carencias, erros, pendentesAnimais, 0, 0, mudancas, online, erro, bastaoFora, balancaFora, eventos
    )

    @Test
    fun tudoCerto_semAlerta() = assertTrue(montar().isEmpty())

    @Test
    fun variosCadastrosRecusados_viramUm() {
        val a = montar(erros = mapOf(1L to "RFID repetido", 2L to "Sem raça")).single()
        assertEquals("2 cadastros recusados", a.titulo)
        assertEquals(listOf("RFID repetido", "Sem raça"), a.itens.map { it.texto })
        assertEquals("Ver cadastros", a.acao(true, PerfilTelas.COMPLETO))
    }

    @Test
    fun umCadastroRecusado_mostraBrincoEMotivo() {
        val a = montar(erros = mapOf(1L to "RFID repetido")).single()
        assertEquals("Cadastro recusado: brinco 101", a.titulo)
        assertEquals("RFID repetido", a.detalhe)
    }

    @Test
    fun animalRecusadoQueNaoEstaNaLista_naoQuebra() {
        val a = montar(erros = mapOf(99L to "Erro")).single()
        assertEquals("1 cadastro recusado", a.titulo)
        assertNull(a.acao(true, PerfilTelas.COMPLETO))
    }

    @Test
    fun bastaoEBalancaDesligados_viramUmENaoContamNoSelo() {
        val l = montar(bastaoFora = true, balancaFora = true)
        assertEquals("Bastão e balança desligados", l.single().titulo)
        assertEquals(0, l.quePedemAtencao())
    }

    @Test
    fun semInternet_naoRepeteAvisos() {
        // antes eram três: falha na sincronização, sem conexão e aguardando envio
        val l = montar(online = false, erro = "Não consegui sincronizar", pendentesAnimais = 1, mudancas = 2)
        assertEquals("1 animal, 2 mudanças no celular. Sobe sozinho quando a internet voltar.", l.single().detalhe)
        assertNull(l.single().acao(false, PerfilTelas.COMPLETO))
        assertEquals("Sem internet", montar(online = false).single().titulo)
    }

    @Test
    fun carencia_primeiroQuemLiberaAntes_eNaoVaiParaOInicio() {
        val l = montar(carencias = mapOf("r1" to "2027-02-10", "r2" to "2027-01-05", "r3" to ""))
        val a = l.single()
        assertEquals(listOf("102", "101", "103"), a.itens.map { it.animal?.brinco })
        assertTrue(a.detalhe.endsWith("A mais curta vai até 05/01/2027."))
        assertTrue(l.importantesParaInicio().isEmpty())
    }

    @Test
    fun pesagemPelaMetade_levaOEstagio() {
        val agora = System.currentTimeMillis()
        val ev = listOf(1L, 2L, 3L).map {
            Evento(fazendaId = "f", tipo = TipoEvento.PESAGEM, brinco = "10$it", titulo = "Pesagem registrada", dataHora = agora)
        }
        val a = montar(eventos = ev).single()
        assertEquals("Recria", a.itens.single().lote)
        assertEquals("1 pesagem pela metade", a.titulo)
        assertEquals("Estágio Recria: 3 de 4 pesados.", a.detalhe)
        assertEquals("Continuar pesagem", a.acao(true, PerfilTelas.COMPLETO))
        assertNull(a.acao(true, PerfilTelas.VETERINARIO))
        assertEquals("Hoje", haQuantosDias(a.itens.single().quando!!, agora))
        assertEquals(1, montar(eventos = ev).importantesParaInicio().size)
    }

    @Test
    fun osMaisGravesPrimeiro() {
        val l = montar(
            carencias = mapOf("r1" to "2027-02-10"), erros = mapOf(2L to "x"), erro = "Falhou", bastaoFora = true
        )
        assertEquals(
            listOf(TipoAlerta.CADASTRO_RECUSADO, TipoAlerta.ENVIO_FALHOU, TipoAlerta.CARENCIA, TipoAlerta.EQUIPAMENTO),
            l.map { it.tipo }
        )
    }

    @Test
    fun dispensado_voltaSeMudarOsAnimais() {
        val antes = montar(carencias = mapOf("r1" to "2027-02-10", "r2" to "2027-02-10")).single()
        val igual = montar(carencias = mapOf("r1" to "2027-02-10", "r2" to "2027-02-10")).single()
        val outro = montar(carencias = mapOf("r1" to "2027-02-10", "r3" to "2027-02-10")).single()
        assertEquals(antes.assinatura(), igual.assinatura())
        assertNotEquals(antes.assinatura(), outro.assinatura())
    }

    @Test
    fun equipamentoSoContaSeEstiverSalvo() {
        val fora = EstadoBastao(StatusBastao.DESCONECTADO)
        assertTrue(equipamentoFora(true, "AA:BB", fora))
        assertFalse(equipamentoFora(true, null, fora))
        assertFalse(equipamentoFora(true, "AA:BB", EstadoBastao(StatusBastao.CONECTADO)))
    }
}
