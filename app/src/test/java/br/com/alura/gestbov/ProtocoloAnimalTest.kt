package br.com.alura.gestbov

import br.com.alura.gestbov.api.*
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

/** Etapas de protocolo: leitura da base e, principalmente, como a situação envelhece sem internet. */
class ProtocoloAnimalTest {

    private fun etapa(
        s: SituacaoEtapa, prevista: String? = "2026-12-20", limite: String? = "2026-12-25",
        porIdade: Boolean = false, idadeMax: Int? = null, informou: Boolean = true
    ) = EtapaDoProtocolo("e", "Reforço", 2, s, prevista, limite, null,
        listOf(ItemDaEtapa("i", "Vacina", 2.0, "ml")), porIdade, idadeMax, informou)

    private fun EtapaDoProtocolo.no(dia: String, nasceu: LocalDate? = null) = em(dia, nasceu).situacao

    @Test
    fun previstaVenceEDepoisAtrasa() {
        val e = etapa(SituacaoEtapa.PREVISTA)
        assertEquals(SituacaoEtapa.PREVISTA, e.no("2026-12-19"))
        assertEquals(SituacaoEtapa.PENDENTE, e.no("2026-12-20"))
        assertEquals(SituacaoEtapa.PENDENTE, e.no("2026-12-25"))
        assertEquals(SituacaoEtapa.ATRASADA, e.no("2026-12-26"))
    }

    @Test
    fun passouDaIdadeNuncaViraAplicar() {
        val nasceu = LocalDate.of(2026, 4, 25) // 8 meses em 25/12
        for (s in listOf(SituacaoEtapa.PENDENTE, SituacaoEtapa.PREVISTA, SituacaoEtapa.PROGRAMADA, SituacaoEtapa.INCOMPLETA, SituacaoEtapa.SUSPENSA)) {
            val depois = etapa(s, porIdade = true, idadeMax = 8).em("2026-12-26", nasceu)
            assertEquals(SituacaoEtapa.FORA_DA_JANELA, depois.situacao)
            assertFalse(depois.podeAplicar)
        }
        assertEquals(SituacaoEtapa.PENDENTE, etapa(SituacaoEtapa.PENDENTE, porIdade = true, idadeMax = 8).no("2026-12-25", nasceu))
    }

    @Test
    fun marcadaDentroDaIdadeSoAtrasa() = assertEquals(
        SituacaoEtapa.ATRASADA,
        etapa(SituacaoEtapa.PROGRAMADA, porIdade = true, idadeMax = 12).no("2026-12-26", LocalDate.of(2026, 4, 25))
    )

    @Test
    fun semSaberAIdadeMaximaNaoArrisca() {
        assertEquals(SituacaoEtapa.FORA_DA_JANELA, etapa(SituacaoEtapa.PENDENTE, porIdade = true, informou = false).no("2026-12-26"))
        assertEquals(SituacaoEtapa.FORA_DA_JANELA, etapa(SituacaoEtapa.PENDENTE, porIdade = true, idadeMax = 8).no("2026-12-26"))
        assertEquals(SituacaoEtapa.ATRASADA, etapa(SituacaoEtapa.PENDENTE, porIdade = true).no("2026-12-26"))
    }

    @Test
    fun resolvidaESuspensaNaoEnvelhecem() {
        for (s in listOf(SituacaoEtapa.REALIZADA, SituacaoEtapa.DISPENSADA, SituacaoEtapa.SUSPENSA, SituacaoEtapa.AGUARDANDO_ETAPA, SituacaoEtapa.REQUER_DECISAO))
            assertEquals(s, etapa(s).no("2027-06-01"))
    }

    @Test
    fun idadeComoNaBase() {
        assertEquals(LocalDate.of(2026, 3, 1), dataDaIdade(LocalDate.of(2025, 8, 31), 6))
        assertEquals(LocalDate.of(2026, 2, 28), dataDaIdade(LocalDate.of(2025, 8, 28), 6))
        assertEquals(LocalDate.of(2026, 1, 15), dataDaIdade(LocalDate.of(2025, 12, 15), 1))
    }

    @Test
    fun conheceTodasAsSituacoesDaBase() {
        val daBase = ("realizada feita_fora dispensada pendente atrasada incompleta fora_da_janela sem_data requer_decisao " +
                "aguardando_referencia disponivel prevista programada suspensa aguardando_etapa anterior_ao_vinculo nao_se_aplica").split(" ")
        daBase.forEach { assertEquals(it, SituacaoEtapa.de(it).codigo) }
        assertEquals(daBase.toSet(), SituacaoEtapa.entries.map { it.codigo }.filter { it.isNotEmpty() }.toSet())
        assertEquals(SituacaoEtapa.DESCONHECIDA, SituacaoEtapa.de("nova_situacao"))
        assertFalse(etapa(SituacaoEtapa.DESCONHECIDA).podeAplicar)
    }

    @Test
    fun leVariosProtocolosEVariosProdutos() {
        val json = JsonParser.parseString("""{"items":[
          {"id":"v1","protocolo_id":"p1","protocolo_nome":"Entrada","inicio":"2026-12-01","encerrado_em":null,"etapas":[
            {"etapa_id":"e1","nome":"Chegada","ordem":1,"gatilho":"entrada","estado":"incompleta","faltam":["b"],"prevista":"2026-12-01","limite":null,
             "itens":[{"item_id":"a","item_nome":"Vacina","dose":"2.5","unidade_aplicacao":"ml"},{"item_id":"b","item_nome":"Vermífugo","dose":5}]}]},
          {"id":"v2","protocolo_nome":"Brucelose","etapas":[]},
          {"id":"v3","protocolo_nome":"Velho","encerrado_em":"2026-12-02T10:00:00Z","etapas":[]}]}""").paraProtocolosDoAnimal()
        assertEquals(listOf("Entrada", "Brucelose"), json.map { it.nome })
        val e = json[0].etapas.single()
        assertEquals(2.5, e.itens[0].dose!!, 0.0)
        assertEquals(listOf("b"), e.paraAplicar.map { it.itemId })
        assertNull(e.limite)
        assertTrue(e.podeAplicar)
    }

    @Test
    fun juntaPorEtapaComAtrasadasNaFrente() {
        val lista = JsonParser.parseString("""[
          {"animal_id":"1","brinco":"10","vinculo_id":"v1","protocolo_nome":"Entrada","etapa_id":"x","etapa_nome":"Chegada","estado":"pendente"},
          {"animal_id":"2","brinco":"11","vinculo_id":"v2","protocolo_nome":"Entrada","etapa_id":"x","etapa_nome":"Chegada","estado":"pendente"},
          {"animal_id":"3","brinco":"12","vinculo_id":"v3","protocolo_nome":"Entrada","etapa_id":"y","etapa_nome":"Reforço","estado":"atrasada"},
          {"animal_id":"4","brinco":"13","vinculo_id":"v4","protocolo_nome":"Entrada","etapa_id":"y","etapa_nome":"Reforço","estado":"fora_da_janela"}]""").paraPendencias()
        val aplicar = lista.porEtapa(GrupoEtapa.APLICAR)
        assertEquals(listOf("Reforço", "Chegada"), aplicar.map { it.etapa })
        assertEquals(listOf(1, 2), aplicar.map { it.pendencias.size })
        assertEquals(1, lista.porEtapa(GrupoEtapa.DECIDIR).single().pendencias.size)
    }
}
