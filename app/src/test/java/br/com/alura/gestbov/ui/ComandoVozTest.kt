package br.com.alura.gestbov.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ComandoVozTest {
    // 28/12/2026, meio-dia
    private val hoje = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 28, 12, 0) }.timeInMillis
    private val op = OpcoesVoz(
        estagios = listOf("Recria", "Engorda", "Cria"),
        pastos = listOf("Pasto do Meio", "Represa"),
        fornecedores = listOf("Agropecuária São José"),
        protocolos = listOf("Entrada padrão", "Aftosa + Ivermectina"),
        hoje = hoje
    )
    private fun ouvir(fala: String) = interpretarComandoVoz(fala, op)

    @Test fun brincoComPalavraAntes() = assertEquals(listOf(ComandoVoz.Brinco("422")), ouvir("Preencher brinco 422"))
    @Test fun brincoDigitoADigito() = assertEquals(listOf(ComandoVoz.Brinco("422")), ouvir("brinco quatro dois dois"))
    @Test fun brincoPorExtenso() = assertEquals(listOf(ComandoVoz.Brinco("1020")), ouvir("brinco mil e vinte"))

    @Test fun pesoPorExtensoEDecimal() {
        assertEquals(listOf(ComandoVoz.Peso(350.0)), ouvir("peso trezentos e cinquenta"))
        assertEquals(listOf(ComandoVoz.Peso(350.5)), ouvir("peso 350,5 kg"))
        assertEquals(listOf(ComandoVoz.Peso(350.5)), ouvir("peso 350 vírgula 5"))
        assertEquals(listOf(ComandoVoz.Peso(350.0)), ouvir("peso de entrada 350kg"))
    }

    @Test fun idadeEmMesesOuAnos() {
        assertEquals(listOf(ComandoVoz.Idade(18)), ouvir("idade 18 meses"))
        assertEquals(listOf(ComandoVoz.Idade(24)), ouvir("idade 2 anos"))
    }

    @Test fun variosNumaFala() = assertEquals(
        listOf(ComandoVoz.Brinco("422"), ComandoVoz.Peso(350.0), ComandoVoz.Sexo(true), ComandoVoz.Raca("Nelore"), ComandoVoz.Salvar),
        ouvir("brinco 422 peso 350 macho nelore salvar")
    )

    @Test fun categoriaNaoMudaSexo() {
        assertEquals(listOf(ComandoVoz.Categoria("Vaca")), ouvir("vaca"))
        assertEquals(listOf(ComandoVoz.Categoria("Boi")), ouvir("categoria boi"))
        assertEquals(listOf(ComandoVoz.Sexo(false), ComandoVoz.Categoria("Novilha")), ouvir("fêmea novilha"))
    }

    @Test fun conversaNaoViraComando() {
        assertEquals(emptyList<ComandoVoz>(), ouvir("passa o boi aí"))
        assertEquals(emptyList<ComandoVoz>(), ouvir("segura essa vaca que ela vai pular"))
    }

    @Test fun nomesDaFazenda() {
        assertEquals(listOf(ComandoVoz.Estagio("Recria", true), ComandoVoz.Pasto("Pasto do Meio", true)), ouvir("estágio recria pasto do meio"))
        assertEquals(listOf(ComandoVoz.Fornecedor("Agropecuária São José")), ouvir("fornecedor agropecuária são josé"))
        assertEquals(listOf(ComandoVoz.Protocolo("Entrada padrão")), ouvir("protocolo entrada padrão"))
        assertEquals(listOf(ComandoVoz.Origem("compra")), ouvir("origem compra"))
    }

    @Test fun nomeNovoDeEstagioVemMarcado() =
        assertEquals(listOf(ComandoVoz.Estagio("Terminação", false)), ouvir("estágio terminação"))

    @Test fun datas() {
        assertEquals(listOf(ComandoVoz.Entrada("28/12/2026")), ouvir("entrada hoje"))
        assertEquals(listOf(ComandoVoz.Entrada("27/12/2026")), ouvir("chegou ontem"))
        assertEquals(listOf(ComandoVoz.Nascimento("15/03/2025")), ouvir("nasceu 15 de março de 2025"))
        assertEquals(listOf(ComandoVoz.Nascimento("03/05/2025")), ouvir("data de nascimento dia 3 do 5 de 2025"))
        assertEquals(listOf(ComandoVoz.Nascimento("15/12/2025")), ouvir("nascimento 15/12/2025"))
        // sem ano e no futuro: o ano passado
        assertEquals(listOf(ComandoVoz.Nascimento("30/12/2025")), ouvir("nasceu 30 de dezembro"))
    }

    @Test fun genealogiaNomeEObservacao() {
        assertEquals(listOf(ComandoVoz.Mae("120"), ComandoVoz.Pai("33")), ouvir("mãe 120 pai 33"))
        assertEquals(listOf(ComandoVoz.Nome("Estrela")), ouvir("nome estrela"))
        assertEquals(listOf(ComandoVoz.Observacao("Mancando da pata direita"), ComandoVoz.Salvar), ouvir("observação mancando da pata direita salvar"))
        assertEquals(listOf(ComandoVoz.Sisbov("105000123456789")), ouvir("sisbov 105000123456789"))
    }

    @Test fun limparEParar() {
        assertEquals(listOf(ComandoVoz.Limpar(CampoVoz.OBSERVACAO)), ouvir("limpar observação"))
        assertEquals(listOf(ComandoVoz.Parar), ouvir("parar de ouvir"))
    }

    @Test fun errosViramAlerta() {
        assertTrue(ouvir("brinco").single() is ComandoVoz.Erro)
        assertTrue(ouvir("peso cinco mil").single() is ComandoVoz.Erro)
        assertTrue(ouvir("raça zebu azul").single() is ComandoVoz.Erro)
        assertTrue(ouvir("fornecedor joão da esquina").single() is ComandoVoz.Erro)
        assertTrue(ouvir("nascimento 40 de março").single() is ComandoVoz.Erro)
        assertTrue(ouvir("entrada 15 de março de 2027").single() is ComandoVoz.Erro)
    }

    // ------------------------------------------------ conferir antes de salvar
    @Test fun confirmarECorrigir() {
        assertEquals(listOf(ComandoVoz.Confirmar), ouvir("confirmar"))
        assertEquals(listOf(ComandoVoz.Confirmar), ouvir("sim"))
        assertEquals(listOf(ComandoVoz.Confirmar), ouvir("isso mesmo"))
        assertEquals(listOf(ComandoVoz.Corrigir), ouvir("corrigir"))
        assertEquals(listOf(ComandoVoz.Corrigir), ouvir("não"))
        assertEquals(listOf(ComandoVoz.Desfazer), ouvir("desfazer"))
    }

    @Test fun simNoMeioDaFraseNaoConfirma() =
        assertEquals(listOf(ComandoVoz.Brinco("422")), ouvir("sim brinco 422"))
}
