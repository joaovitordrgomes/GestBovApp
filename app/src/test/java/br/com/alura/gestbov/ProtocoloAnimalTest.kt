package br.com.alura.gestbov

import br.com.alura.gestbov.api.*
import com.google.gson.Gson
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

    // o formato de docs/protocolos-doses.md
    private val doAnimal = """{"hoje":"2026-12-30","animal":{"id":"a1","brinco":"214","status":"ativo"},"protocolos":[
      {"vinculo_id":"v1","protocolo":{"id":"p1","nome":"Bezerra completa","ativo":true},"inicio":"2026-12-05","vigente":true,"encerrado_em":null,"etapas":[
        {"etapa_id":"e1","nome":"Entrada","ordem":1,"gatilho":"entrada","filtro_sexo":null,"idade_min_meses":null,"idade_max_meses":null,
         "grupo":"aplicar","estado":"incompleta","prevista":null,"limite":null,"aviso":null,"faltam":["b"],
         "itens":[{"item_id":"a","item_nome":"Ivomec","dose":5.0,"unidade_aplicacao":"ml","saldo":100.0},{"item_id":"b","item_nome":"Vacina Y","dose":2.0,"unidade_aplicacao":"ml","saldo":0.0}],
         "execucao":{"id":"x1","situacao":"realizada","data":"2026-12-05","justificativa":null,"registrado_por_nome":"João Peão",
           "aplicados":[{"item_id":"a","item_nome":"Ivomec","dose":5.0,"unidade":"ml","data":"2026-12-05"}],"pulados":[]}},
        {"etapa_id":"e3","nome":"Brucelose","ordem":3,"gatilho":"idade","filtro_sexo":"femea","idade_min_meses":3,"idade_max_meses":8,
         "grupo":"aplicar","estado":"pendente","prevista":"2026-09-10","limite":"2027-02-10","aviso":null,"faltam":[],
         "itens":[{"item_id":"c","item_nome":"B19","dose":2.0,"unidade_aplicacao":"ml"}],"execucao":null},
        {"etapa_id":"e4","nome":"Antiga","ordem":4,"gatilho":"manual","estado":"dispensada","faltam":[],"itens":[],"removida":true,
         "execucao":{"data":"2026-12-06","justificativa":"Já tomou","registrado_por_nome":"Ana","aplicados":[]}}]},
      {"vinculo_id":"v2","protocolo":{"id":"p2","nome":"Parado","ativo":false},"inicio":"2026-12-05","vigente":false,"encerrado_em":null,"etapas":[]},
      {"vinculo_id":"v3","protocolo":{"id":"p3","nome":"Velho","ativo":true},"encerrado_em":"2026-12-20T13:00:00+00:00","etapas":[]}]}"""

    @Test
    fun leOsProtocolosDoAnimal() {
        val lista = JsonParser.parseString(doAnimal).paraProtocolosDoAnimal()
        assertEquals(listOf("v1", "v2"), lista.map { it.id })
        assertEquals("p1", lista[0].protocoloId)
        assertEquals(listOf(true, false), lista.map { it.vigente })
        val (entrada, brucelose, antiga) = lista[0].etapas
        assertEquals(SituacaoEtapa.INCOMPLETA, entrada.situacao)
        assertEquals(listOf("b"), entrada.paraAplicar.map { it.itemId })
        assertEquals(DoseDada("Ivomec", 5.0, "ml", "2026-12-05"), entrada.aplicados.single())
        assertEquals("João Peão", entrada.registradaPor)
        assertTrue(brucelose.porIdade)
        assertEquals(3 to 8, brucelose.idadeMinMeses to brucelose.idadeMaxMeses)
        assertEquals("Já tomou", antiga.justificativa)
        assertFalse(antiga.podeAplicar || antiga.podeAdiar || antiga.podePular)
    }

    @Test
    fun feitaEmParteNaoAdiaSoPulaOQueFalta() {
        val e = JsonParser.parseString(doAnimal).paraProtocolosDoAnimal()[0].etapas[0]
        assertTrue(e.podeAplicar && e.podePular)
        assertFalse(e.podeAdiar)
    }

    @Test
    fun oQueCadaSituacaoAceita() {
        fun pode(s: SituacaoEtapa) = etapa(s).let { Triple(it.podeAplicar, it.podeAdiar, it.podePular) }
        assertEquals(Triple(true, true, true), pode(SituacaoEtapa.ATRASADA))
        assertEquals(Triple(true, true, true), pode(SituacaoEtapa.REQUER_DECISAO))
        assertEquals(Triple(true, false, false), pode(SituacaoEtapa.DISPONIVEL))
        // passou da idade: nunca aplicar, e marcar outro dia só empurra
        assertEquals(Triple(false, false, true), pode(SituacaoEtapa.FORA_DA_JANELA))
        assertEquals(Triple(false, false, true), pode(SituacaoEtapa.SEM_DATA))
        // pulou sem querer: marcar outro dia desfaz
        assertEquals(Triple(false, true, false), pode(SituacaoEtapa.DISPENSADA))
        for (s in listOf(SituacaoEtapa.REALIZADA, SituacaoEtapa.NAO_SE_APLICA, SituacaoEtapa.AGUARDANDO_ETAPA, SituacaoEtapa.DESCONHECIDA))
            assertEquals(s.name, Triple(false, false, false), pode(s))
    }

    @Test
    fun recusaAIdadePelaDataDaDose() {
        val b19 = JsonParser.parseString(doAnimal).paraProtocolosDoAnimal()[0].etapas[1]
        val nasceu = LocalDate.of(2026, 6, 10)
        assertNotNull(b19.recusa(nasceu, LocalDate.of(2026, 9, 9)))
        assertNull(b19.recusa(nasceu, LocalDate.of(2026, 9, 10)))
        assertNull(b19.recusa(nasceu, LocalDate.of(2027, 2, 10)))
        assertNotNull(b19.recusa(nasceu, LocalDate.of(2027, 2, 11)))
        assertNotNull(b19.recusa(null, LocalDate.of(2026, 12, 30)))
        assertNull(etapa(SituacaoEtapa.PENDENTE).recusa(null, LocalDate.of(2026, 12, 30)))
    }

    @Test
    fun mandaOQueABaseEspera() {
        val g = Gson()
        assertEquals("""{"animal_ids":["a1"]}""", g.toJson(VincularProtocoloRequest(listOf("a1"))))
        assertEquals("""{"data":"2026-12-28","itens":[{"item_id":"b","dose":2.5}]}""", g.toJson(AcaoEtapa.Realizar("2026-12-28", listOf(DoseAplicada("b", 2.5)))))
        assertEquals("""{"data":"2027-01-05"}""", g.toJson(AcaoEtapa.Adiar("2027-01-05", null)))
        assertEquals("""{"data":"2026-12-28","justificativa":"Em falta","faltam":["b"]}""", g.toJson(AcaoEtapa.Pular("2026-12-28", "Em falta", listOf("b"))))
        // sem "faltam" = a etapa inteira; mandar vazio seria recusado
        assertFalse("faltam" in g.toJson(AcaoEtapa.Pular("2026-12-28", "Em falta", null)))
    }

    @Test
    fun avisaSoOQueATelaNaoMostra() {
        val r = JsonParser.parseString("""{"avisos":[{"code":"etapa_incompleta","msg":"a"},{"code":"estoque_negativo","msg":"Reponha"},{"code":"fora_do_prazo","msg":"b"}]}""")
        assertEquals(listOf("Reponha"), r.avisosDoProtocolo())
        assertEquals(emptyList<String>(), JsonParser.parseString("{}").avisosDoProtocolo())
    }

    private fun pendencia(animal: Int, etapa: String, nome: String, estado: String) =
        """{"vinculo_id":"v$animal","animal":{"id":"$animal","brinco":"1$animal"},"protocolo":{"id":"p","nome":"Entrada"},
            "etapa":{"etapa_id":"$etapa","nome":"$nome","ordem":1,"gatilho":"entrada","idade_max_meses":null},
            "grupo":"aplicar","estado":"$estado","prevista":"2026-12-26","limite":"2026-12-29","aviso":null,"faltam":[],
            "itens":[{"item_id":"a","item_nome":"Vacina Y","dose":2.0,"unidade_aplicacao":"ml"}]}"""

    @Test
    fun repetidoEntreDuasPaginasFicaSoOMaisNovo() {
        val p1 = JsonParser.parseString("""{"items":[${pendencia(1, "x", "Chegada", "atrasada")},${pendencia(1, "y", "Reforço", "pendente")}]}""")
        val p2 = JsonParser.parseString("""{"items":[${pendencia(1, "x", "Chegada", "incompleta")},${pendencia(2, "x", "Chegada", "pendente")}]}""")
        val lista = listOf(p1, p2).juntarPaginas().paraPendencias()
        assertEquals(listOf("v1x", "v1y", "v2x"), lista.map { it.vinculoId + it.etapa.id })
        assertEquals(SituacaoEtapa.INCOMPLETA, lista[0].etapa.situacao)
    }

    @Test
    fun juntaAsPaginasEAgrupaPorEtapaComAtrasadasNaFrente() {
        val p1 = JsonParser.parseString("""{"items":[${pendencia(1, "x", "Chegada", "pendente")},${pendencia(2, "x", "Chegada", "pendente")}],"proximo_cursor":"abc"}""")
        val p2 = JsonParser.parseString("""{"items":[${pendencia(3, "y", "Reforço", "atrasada")},${pendencia(4, "y", "Reforço", "fora_da_janela")}],"proximo_cursor":null}""")
        assertEquals("abc", p1.proximoCursor())
        assertNull(p2.proximoCursor())
        val lista = listOf(p1, p2).juntarPaginas().paraPendencias()
        assertEquals(4, lista.size)
        assertEquals("2026-12-29", lista[0].etapa.limite)
        assertEquals("Vacina Y", lista[0].etapa.itens.single().nome)
        val aplicar = lista.porEtapa(GrupoEtapa.APLICAR)
        assertEquals(listOf("Reforço", "Chegada"), aplicar.map { it.etapa })
        assertEquals(listOf(1, 2), aplicar.map { it.pendencias.size })
        assertEquals(1, lista.porEtapa(GrupoEtapa.DECIDIR).single().pendencias.size)
    }
}
