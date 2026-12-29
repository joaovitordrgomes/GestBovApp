package br.com.alura.gestbov.ui

import java.text.Normalizer
import java.util.Calendar
import java.util.Locale

// ======================================================================================
// Comando por voz do cadastro — a parte que ENTENDE a fala (Kotlin puro, com testes).
// O microfone (Android) fica em MicrofoneVoz.kt.
//
// Cada campo tem palavras que o chamam ("brinco", "peso", "data de entrada"...). A fala é
// cortada nessas palavras; o que vem depois de cada uma é o valor daquele campo:
//   "brinco 422 peso 350 macho raça nelore pasto do meio salvar"
// Erros ("brinco" sem número, raça que não existe, data impossível) viram ComandoVoz.Erro,
// e a tela dá o alerta sonoro. Conversa que não tem palavra de campo é ignorada em silêncio
// (o microfone fica ligado no curral, perto de gente falando).
// ======================================================================================

/** Campos e ações que a voz conhece (também para "limpar <campo>"). */
enum class CampoVoz(val rotulo: String) {
    BRINCO("brinco"), SISBOV("SISBOV"), NOME("nome"), SEXO("sexo"), RACA("raça"),
    CATEGORIA("categoria"), ESTAGIO("estágio"), PASTO("pasto"), ORIGEM("origem"),
    FORNECEDOR("fornecedor"), PROTOCOLO("protocolo"), PESO("peso"), IDADE("idade"),
    NASCIMENTO("nascimento"), ENTRADA("data de entrada"), MAE("mãe"), PAI("pai"),
    OBSERVACAO("observação"),
    // daqui para baixo não são campos: só palavras de ação
    MACHO("macho"), FEMEA("fêmea"), SALVAR("salvar"), PARAR("parar"), LIMPAR("limpar"),
    CONFIRMAR("confirmar"), CORRIGIR("corrigir"), DESFAZER("desfazer")
}

/** O que o peão pediu. Uma fala pode trazer vários. */
sealed class ComandoVoz {
    data class Brinco(val numero: String) : ComandoVoz()
    data class Sisbov(val numero: String) : ComandoVoz()
    data class Nome(val texto: String) : ComandoVoz()
    /** Só "macho" ou "fêmea" mudam o sexo (boi, vaca... são categoria). */
    data class Sexo(val macho: Boolean) : ComandoVoz()
    data class Raca(val nome: String) : ComandoVoz()
    data class Categoria(val nome: String) : ComandoVoz()
    /** [conhecido] = já existe na fazenda; false = nome novo, como foi falado. */
    data class Estagio(val nome: String, val conhecido: Boolean) : ComandoVoz()
    data class Pasto(val nome: String, val conhecido: Boolean) : ComandoVoz()
    /** "nascimento", "compra" ou "transferencia" (valores da base). */
    data class Origem(val valor: String) : ComandoVoz()
    data class Fornecedor(val nome: String) : ComandoVoz()
    data class Protocolo(val nome: String) : ComandoVoz()
    data class Peso(val kg: Double) : ComandoVoz()
    data class Idade(val meses: Int) : ComandoVoz()
    /** dd/MM/aaaa */
    data class Nascimento(val data: String) : ComandoVoz()
    /** dd/MM/aaaa */
    data class Entrada(val data: String) : ComandoVoz()
    data class Mae(val brinco: String) : ComandoVoz()
    data class Pai(val brinco: String) : ComandoVoz()
    data class Observacao(val texto: String) : ComandoVoz()
    data class Limpar(val campo: CampoVoz) : ComandoVoz()
    object Salvar : ComandoVoz()
    object Parar : ComandoVoz()
    /** Responde "sim" à pergunta aberta (revisão do cadastro, desfazer). */
    object Confirmar : ComandoVoz()
    /** Responde "não": volta para corrigir. */
    object Corrigir : ComandoVoz()
    /** Desfazer o último cadastro (o app pergunta antes). */
    object Desfazer : ComandoVoz()
    /** Pediu um campo mas o valor não deu: a tela avisa com som. */
    data class Erro(val mensagem: String) : ComandoVoz()
}

/** O que a fazenda tem, para casar o que foi falado com o nome certo. */
data class OpcoesVoz(
    val racas: List<String> = RACAS,
    val categorias: List<String> = categoriasPara(br.com.alura.gestbov.data.Sexo.MACHO) +
            categoriasPara(br.com.alura.gestbov.data.Sexo.FEMEA),
    val estagios: List<String> = emptyList(),
    val pastos: List<String> = emptyList(),
    val fornecedores: List<String> = emptyList(),
    val protocolos: List<String> = emptyList(),
    /** "hoje" das datas (ms). */
    val hoje: Long = System.currentTimeMillis()
)

// ------------------------------------------------------------------ palavras que chamam campos

private val GATILHOS: List<Pair<List<String>, CampoVoz>> = listOf(
    "data de nascimento" to CampoVoz.NASCIMENTO, "nasceu em" to CampoVoz.NASCIMENTO,
    "nascimento" to CampoVoz.NASCIMENTO, "nasceu" to CampoVoz.NASCIMENTO,
    "data de entrada" to CampoVoz.ENTRADA, "data da entrada" to CampoVoz.ENTRADA,
    "chegou em" to CampoVoz.ENTRADA, "chegou" to CampoVoz.ENTRADA, "entrada" to CampoVoz.ENTRADA,
    "peso de entrada" to CampoVoz.PESO, "peso" to CampoVoz.PESO, "pesa" to CampoVoz.PESO,
    "numero do brinco" to CampoVoz.BRINCO, "brinco" to CampoVoz.BRINCO, "brinca" to CampoVoz.BRINCO,
    "sisbov" to CampoVoz.SISBOV, "nome" to CampoVoz.NOME,
    "raca" to CampoVoz.RACA, "categoria" to CampoVoz.CATEGORIA,
    "estagio" to CampoVoz.ESTAGIO, "lote" to CampoVoz.ESTAGIO, "pasto" to CampoVoz.PASTO,
    "origem" to CampoVoz.ORIGEM, "fornecedor" to CampoVoz.FORNECEDOR, "comprado de" to CampoVoz.FORNECEDOR,
    "protocolo" to CampoVoz.PROTOCOLO, "idade" to CampoVoz.IDADE,
    "mae" to CampoVoz.MAE, "matriz" to CampoVoz.MAE, "pai" to CampoVoz.PAI,
    "observacoes" to CampoVoz.OBSERVACAO, "observacao" to CampoVoz.OBSERVACAO,
    "obs" to CampoVoz.OBSERVACAO, "anotacao" to CampoVoz.OBSERVACAO,
    "sexo" to CampoVoz.SEXO, "macho" to CampoVoz.MACHO, "femea" to CampoVoz.FEMEA,
    "salvar" to CampoVoz.SALVAR, "salva" to CampoVoz.SALVAR, "gravar" to CampoVoz.SALVAR,
    "parar de ouvir" to CampoVoz.PARAR, "desligar o microfone" to CampoVoz.PARAR,
    "desligar microfone" to CampoVoz.PARAR, "parar microfone" to CampoVoz.PARAR,
    "limpar" to CampoVoz.LIMPAR, "apagar" to CampoVoz.LIMPAR,
    "confirmar" to CampoVoz.CONFIRMAR, "confirma" to CampoVoz.CONFIRMAR, "confirmado" to CampoVoz.CONFIRMAR,
    "pode salvar" to CampoVoz.CONFIRMAR, "pode gravar" to CampoVoz.CONFIRMAR, "esta certo" to CampoVoz.CONFIRMAR,
    "corrigir" to CampoVoz.CORRIGIR, "cancelar" to CampoVoz.CORRIGIR, "cancela" to CampoVoz.CORRIGIR,
    "voltar e editar" to CampoVoz.CORRIGIR, "esta errado" to CampoVoz.CORRIGIR,
    "desfazer" to CampoVoz.DESFAZER, "desfaz" to CampoVoz.DESFAZER
).map { (frase, campo) -> frase.split(' ') to campo }
    .sortedByDescending { it.first.size } // "peso de entrada" antes de "peso" e de "entrada"

// ------------------------------------------------------------------ números

private val UNIDADES = mapOf(
    "zero" to 0, "um" to 1, "uma" to 1, "dois" to 2, "duas" to 2, "tres" to 3, "quatro" to 4,
    "cinco" to 5, "seis" to 6, "sete" to 7, "oito" to 8, "nove" to 9, "dez" to 10, "onze" to 11,
    "doze" to 12, "treze" to 13, "quatorze" to 14, "catorze" to 14, "quinze" to 15,
    "dezesseis" to 16, "dezessete" to 17, "dezoito" to 18, "dezenove" to 19
)
private val DEZENAS = mapOf(
    "vinte" to 20, "trinta" to 30, "quarenta" to 40, "cinquenta" to 50, "sessenta" to 60,
    "setenta" to 70, "oitenta" to 80, "noventa" to 90
)
private val CENTENAS = mapOf(
    "cem" to 100, "cento" to 100, "duzentos" to 200, "duzentas" to 200, "trezentos" to 300,
    "trezentas" to 300, "quatrocentos" to 400, "quatrocentas" to 400, "quinhentos" to 500,
    "quinhentas" to 500, "seiscentos" to 600, "seiscentas" to 600, "setecentos" to 700,
    "setecentas" to 700, "oitocentos" to 800, "oitocentas" to 800, "novecentos" to 900, "novecentas" to 900
)
private val MESES = mapOf(
    "janeiro" to 1, "fevereiro" to 2, "marco" to 3, "abril" to 4, "maio" to 5, "junho" to 6,
    "julho" to 7, "agosto" to 8, "setembro" to 9, "outubro" to 10, "novembro" to 11, "dezembro" to 12
)

internal fun semAcento(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

private fun ehNumeroDigitado(t: String) =
    t.isNotEmpty() && t.first().isDigit() && t.all { it.isDigit() || it == ',' || it == '.' }

private fun ehPalavraDeNumero(t: String): Boolean =
    ehNumeroDigitado(t) || t in UNIDADES || t in DEZENAS || t in CENTENAS || t == "mil"

/** Soma de um número por extenso a partir de [inicio] ("trezentos e quarenta e oito"). */
private fun lerExtenso(t: List<String>, inicio: Int, pararEmUnidadeSeguida: Boolean): Pair<Int, Int>? {
    var i = inicio
    var total = 0
    var parte = 0
    var leu = false
    while (i < t.size) {
        val p = t[i]
        when {
            p == "e" && leu && i + 1 < t.size && !ehNumeroDigitado(t[i + 1]) && ehPalavraDeNumero(t[i + 1]) -> { i++; continue }
            p in CENTENAS -> { parte += CENTENAS.getValue(p); leu = true }
            p in DEZENAS -> { parte += DEZENAS.getValue(p); leu = true }
            p in UNIDADES -> {
                // "três cinco" numa data: o segundo número já é o mês
                if (pararEmUnidadeSeguida && leu && parte % 10 != 0) break
                parte += UNIDADES.getValue(p); leu = true
            }
            p == "mil" -> { total += (if (parte == 0) 1 else parte) * 1000; parte = 0; leu = true }
            else -> break
        }
        i++
    }
    return if (leu) (total + parte) to (i - inicio) else null
}

/**
 * Lê um número a partir de [inicio]: dígitos ("422", "350,5", "4 2 2") ou por extenso
 * ("quatrocentos e vinte e dois", "quatro dois dois"). Devolve o texto e quantos tokens usou.
 */
internal fun lerNumero(t: List<String>, inicio: Int): Pair<String, Int>? {
    var i = inicio
    if (i >= t.size) return null
    if (ehNumeroDigitado(t[i])) {
        val sb = StringBuilder()
        while (i < t.size && ehNumeroDigitado(t[i])) {
            sb.append(t[i]); i++
            if (i + 1 < t.size && t[i] in setOf("virgula", "ponto") && t[i + 1].all { it.isDigit() }) {
                sb.append(',').append(t[i + 1]); i += 2
                break
            }
        }
        return sb.toString() to (i - inicio)
    }
    if (!ehPalavraDeNumero(t[i])) return null
    // unidades em sequência, sem "e": dígito a dígito
    val digitos = mutableListOf<Int>()
    var j = i
    while (j < t.size && (UNIDADES[t[j]] ?: 99) <= 9) { digitos += UNIDADES.getValue(t[j]); j++ }
    if (digitos.size >= 2) return digitos.joinToString("") to (j - inicio)

    val (valor, usados) = lerExtenso(t, i, pararEmUnidadeSeguida = false) ?: return null
    i += usados
    var texto = valor.toString()
    if (i + 1 < t.size && t[i] in setOf("virgula", "ponto")) {
        lerNumero(t, i + 1)?.let { (dec, n) -> texto += ",$dec"; i += 1 + n }
    }
    return texto to (i - inicio)
}

private val CENTENA_COLADA = Regex("([1-9])0([1-9]\\d)")

/**
 * "Trezentos e cinquenta" às vezes chega como 3050 (300 e 50 colados). Só mexe em número acima do
 * peso máximo, que não valeria mesmo: 3050 vira 350, e 1050 continua 1050.
 */
internal fun pesoFalado(numero: String): Double? {
    val kg = numero.replace(',', '.').toDoubleOrNull() ?: return null
    if (kg <= PESO_MAXIMO_KG) return kg
    val (centena, resto) = CENTENA_COLADA.matchEntire(numero)?.destructured ?: return kg
    return (centena + resto).toDouble()
}

/** Um inteiro curto, para datas: um token de dígitos, ou palavras ("quinze", "vinte e cinco"). */
private fun lerInteiroCurto(t: List<String>, inicio: Int): Pair<Int, Int>? {
    if (inicio >= t.size) return null
    val w = t[inicio]
    if (w.all { it.isDigit() }) return w.toIntOrNull()?.let { it to 1 }
    if (ehNumeroDigitado(w)) return null
    return lerExtenso(t, inicio, pararEmUnidadeSeguida = true)
}

// ------------------------------------------------------------------ datas

private fun formatarData(c: Calendar): String = String.format(
    Locale.US, "%02d/%02d/%04d",
    c.get(Calendar.DAY_OF_MONTH), c.get(Calendar.MONTH) + 1, c.get(Calendar.YEAR)
)

private fun dataValida(dia: Int, mes: Int, ano: Int): Calendar? {
    if (mes !in 1..12 || dia !in 1..31 || ano !in 1990..2100) return null
    val c = Calendar.getInstance().apply { isLenient = false; clear(); set(ano, mes - 1, dia) }
    return runCatching { c.timeInMillis; c }.getOrNull()
}

/**
 * "hoje", "ontem", "anteontem", "15 de dezembro", "dia 3 do 5 de 2025", "15/12/2025", "15/12".
 * Sem ano: o ano de hoje (ou o anterior, se a data cair no futuro).
 */
internal fun lerData(valor: List<String>, hoje: Long): String? {
    val hojeCal = Calendar.getInstance().apply { timeInMillis = hoje }
    val v = valor.filter { it !in setOf("dia", "de", "do", "da", "em", "no") }
    if (v.isEmpty()) return null
    when (v.first()) {
        "hoje" -> return formatarData(hojeCal)
        "ontem" -> return formatarData(hojeCal.apply { add(Calendar.DAY_OF_MONTH, -1) })
        "anteontem" -> return formatarData(hojeCal.apply { add(Calendar.DAY_OF_MONTH, -2) })
    }
    val dia: Int
    val mes: Int
    val ano: Int?
    if ('/' in v.first()) {
        val p = v.first().split('/')
        dia = p.getOrNull(0)?.toIntOrNull() ?: return null
        mes = p.getOrNull(1)?.toIntOrNull() ?: return null
        ano = p.getOrNull(2)?.takeIf { it.isNotBlank() }?.toIntOrNull()
    } else {
        val (d, n1) = lerInteiroCurto(v, 0) ?: return null
        dia = d
        var k = n1
        mes = if (k < v.size && v[k] in MESES) {
            MESES.getValue(v[k]).also { k++ }
        } else {
            val (m, n) = lerInteiroCurto(v, k) ?: return null
            k += n
            m
        }
        ano = lerInteiroCurto(v, k)?.first
    }
    val anoFinal = when {
        ano == null -> hojeCal.get(Calendar.YEAR)
        ano < 100 -> 2000 + ano
        else -> ano
    }
    var c = dataValida(dia, mes, anoFinal) ?: return null
    if (ano == null && c.timeInMillis > hoje) c = dataValida(dia, mes, anoFinal - 1) ?: return null
    return formatarData(c)
}

// ------------------------------------------------------------------ nomes da fazenda

internal fun normal(s: String) =
    semAcento(s.lowercase(Locale.forLanguageTag("pt-BR"))).trim().replace(Regex("\\s+"), " ")

private fun distancia(a: String, b: String): Int {
    val d = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        var anterior = d[0]
        d[0] = i
        for (j in 1..b.length) {
            val guardado = d[j]
            d[j] = minOf(d[j] + 1, d[j - 1] + 1, anterior + if (a[i - 1] == b[j - 1]) 0 else 1)
            anterior = guardado
        }
    }
    return d[b.length]
}

/**
 * O nome da lista que mais parece com o que foi falado: igual, um contém o outro (com ou
 * sem o nome do campo na frente: "pasto do meio" acha "Do Meio" e "Pasto do Meio"), ou uma
 * ou duas letras de diferença (o reconhecedor erra acento e plural). null = nenhum.
 */
internal fun escolherOpcao(falado: String, opcoes: List<String>, prefixo: String? = null): String? {
    val f = normal(falado)
    if (f.isEmpty() || opcoes.isEmpty()) return null
    val variantes = listOfNotNull(f, prefixo?.let { "${normal(it)} $f" })
    var melhor: String? = null
    var melhorNota = Int.MAX_VALUE
    for (op in opcoes) {
        val o = normal(op)
        if (o.isEmpty()) continue
        val nota = variantes.minOf { v ->
            when {
                v == o -> 0
                o.endsWith(" $v") || o.startsWith("$v ") -> 1
                v.length >= 4 && (o.contains(v) || v.contains(o)) -> 2
                else -> {
                    val dist = distancia(v, o)
                    if (dist <= maxOf(1, o.length / 5)) 2 + dist else Int.MAX_VALUE
                }
            }
        }
        if (nota < melhorNota) { melhorNota = nota; melhor = op }
    }
    return melhor
}

private fun capitalizar(texto: String): String =
    texto.split(' ').joinToString(" ") { p -> if (p.length <= 2) p else p.replaceFirstChar { it.uppercase() } }
        .replaceFirstChar { it.uppercase() }

// ------------------------------------------------------------------ a fala inteira

internal fun tokens(fala: String): List<String> =
    semAcento(fala.lowercase(Locale.forLanguageTag("pt-BR")))
        .replace(Regex("(\\d)\\s*kg"), "$1 kg")
        .split(Regex("[^a-z0-9,./]+"))
        .map { it.trim('.', ',') }
        .filter { it.isNotBlank() && it != "/" }

/**
 * Quantas palavras a partir de [i] formam um nome da [lista] (o mais comprido), com ou sem
 * o nome do campo na frente ("pasto do meio" para "Pasto do Meio" ou "Do Meio"). 0 = nenhum.
 */
private fun opcaoNoInicio(t: List<String>, i: Int, lista: List<String>, prefixo: String): Int {
    val pre = normal(prefixo).split(' ')
    var melhor = 0
    for (op in lista) {
        var partes = normal(op).split(' ').filter { it.isNotEmpty() }
        if (partes.size > pre.size && partes.subList(0, pre.size) == pre) partes = partes.drop(pre.size)
        if (partes.isNotEmpty() && i + partes.size <= t.size && partes.indices.all { t[i + it] == partes[it] }) {
            melhor = maxOf(melhor, partes.size)
        }
    }
    return melhor
}

private fun gatilhoEm(t: List<String>, i: Int): Pair<CampoVoz, Int>? {
    for ((frase, campo) in GATILHOS) {
        if (i + frase.size <= t.size && frase.indices.all { t[i + it] == frase[it] }) return campo to frase.size
    }
    return null
}

/** O que o valor de um campo virou, e quanto dele foi usado (o resto vai para as palavras soltas). */
private class Leitura(val comando: ComandoVoz?, val usados: Int)

private fun lerCampo(campo: CampoVoz, v: List<String>, op: OpcoesVoz, original: (List<String>) -> String): Leitura {
    fun erro(msg: String, usados: Int = v.size) = Leitura(ComandoVoz.Erro(msg), usados)
    return when (campo) {
        CampoVoz.BRINCO, CampoVoz.SISBOV, CampoVoz.MAE, CampoVoz.PAI -> {
            val n = lerNumero(v, 0)
            val digitos = n?.first?.filter { it.isDigit() }.orEmpty()
            val qual = when (campo) {
                CampoVoz.SISBOV -> "do SISBOV"
                CampoVoz.MAE -> "da mãe"
                CampoVoz.PAI -> "do pai"
                else -> "do brinco"
            }
            if (n == null || digitos.isEmpty()) return erro("Não peguei o número $qual. Fale de novo.", 0)
            when {
                campo == CampoVoz.BRINCO -> Leitura(ComandoVoz.Brinco(digitos), n.second)
                campo == CampoVoz.SISBOV -> Leitura(ComandoVoz.Sisbov(digitos), n.second)
                campo == CampoVoz.MAE -> Leitura(ComandoVoz.Mae(digitos), n.second)
                else -> Leitura(ComandoVoz.Pai(digitos), n.second)
            }
        }
        CampoVoz.PESO -> {
            val n = lerNumero(v, 0) ?: return erro("Não peguei o peso. Fale, por exemplo: peso 350.", 0)
            val kg = pesoFalado(n.first)
            var usados = n.second
            if (usados < v.size && v[usados] in setOf("kg", "quilos", "quilo", "kilos", "kilo")) usados++
            when {
                kg == null -> erro("Não peguei o peso.", usados)
                kg < 10 || kg > PESO_MAXIMO_KG -> erro("Peso de ${n.first} quilos não dá. Confira.", usados)
                else -> Leitura(ComandoVoz.Peso(kg), usados)
            }
        }
        CampoVoz.IDADE -> {
            val n = lerNumero(v, 0) ?: return erro("Não peguei a idade. Fale, por exemplo: idade 18 meses.", 0)
            var usados = n.second
            val anos = usados < v.size && v[usados] in setOf("ano", "anos")
            if (usados < v.size && v[usados] in setOf("ano", "anos", "mes", "meses")) usados++
            val meses = n.first.substringBefore(',').toIntOrNull()?.let { if (anos) it * 12 else it }
            when {
                meses == null -> erro("Não peguei a idade.", usados)
                meses > IDADE_MAXIMA_MESES -> erro("Idade de $meses meses é demais. Confira.", usados)
                else -> Leitura(ComandoVoz.Idade(meses), usados)
            }
        }
        CampoVoz.NASCIMENTO, CampoVoz.ENTRADA -> {
            val data = lerData(v, op.hoje)
            val noFuturo = data != null && data.split('/').let { p ->
                (dataValida(p[0].toInt(), p[1].toInt(), p[2].toInt())?.timeInMillis ?: 0L) > op.hoje
            }
            when {
                data == null -> erro(
                    "Não entendi a data. Fale, por exemplo: " +
                            if (campo == CampoVoz.ENTRADA) "entrada hoje." else "nascimento 15 de março."
                )
                noFuturo -> erro("A data $data é no futuro. Confira.")
                campo == CampoVoz.NASCIMENTO -> Leitura(ComandoVoz.Nascimento(data), v.size)
                else -> Leitura(ComandoVoz.Entrada(data), v.size)
            }
        }
        CampoVoz.NOME ->
            if (v.isEmpty()) erro("Não peguei o nome.") else Leitura(ComandoVoz.Nome(capitalizar(original(v))), v.size)
        CampoVoz.OBSERVACAO ->
            if (v.isEmpty()) erro("Não peguei a observação.")
            else Leitura(ComandoVoz.Observacao(original(v).replaceFirstChar { it.uppercase() }), v.size)
        CampoVoz.RACA -> {
            if (v.isEmpty()) return erro("Não peguei a raça.")
            val r = escolherOpcao(v.joinToString(" "), op.racas)
            if (r == null) erro("Raça \"${original(v)}\" não está na lista.") else Leitura(ComandoVoz.Raca(r), v.size)
        }
        CampoVoz.CATEGORIA -> {
            if (v.isEmpty()) return erro("Não peguei a categoria.")
            val c = escolherOpcao(v.joinToString(" "), op.categorias)
            if (c == null) erro("Categoria \"${original(v)}\" não existe.") else Leitura(ComandoVoz.Categoria(c), v.size)
        }
        CampoVoz.ESTAGIO, CampoVoz.PASTO -> {
            if (v.isEmpty()) return erro("Não peguei o ${campo.rotulo}.")
            val lista = if (campo == CampoVoz.ESTAGIO) op.estagios else op.pastos
            val achou = escolherOpcao(v.joinToString(" "), lista, prefixo = campo.rotulo)
            val nome = achou ?: capitalizar(original(v))
            Leitura(
                if (campo == CampoVoz.ESTAGIO) ComandoVoz.Estagio(nome, achou != null)
                else ComandoVoz.Pasto(nome, achou != null),
                v.size
            )
        }
        CampoVoz.FORNECEDOR, CampoVoz.PROTOCOLO -> {
            if (v.isEmpty()) return erro("Não peguei o ${campo.rotulo}.")
            val lista = if (campo == CampoVoz.FORNECEDOR) op.fornecedores else op.protocolos
            val achou = escolherOpcao(v.joinToString(" "), lista, prefixo = campo.rotulo)
            when {
                achou == null -> erro("${campo.rotulo.replaceFirstChar { it.uppercase() }} \"${original(v)}\" não está cadastrado.")
                campo == CampoVoz.FORNECEDOR -> Leitura(ComandoVoz.Fornecedor(achou), v.size)
                else -> Leitura(ComandoVoz.Protocolo(achou), v.size)
            }
        }
        CampoVoz.ORIGEM -> {
            val w = v.firstOrNull()
            val valor = when {
                w == null -> null
                w.startsWith("nasc") -> "nascimento"
                w.startsWith("compr") -> "compra"
                w.startsWith("transf") -> "transferencia"
                else -> null
            }
            if (valor == null) erro("Origem: diga nascimento, compra ou transferência.", minOf(1, v.size))
            else Leitura(ComandoVoz.Origem(valor), 1)
        }
        else -> Leitura(null, 0)
    }
}

/**
 * Interpreta uma fala do peão no cadastro. Exemplos:
 * "brinco 422 peso 350 macho nelore", "categoria novilha estágio recria pasto do meio",
 * "entrada hoje", "nasceu 15 de março de 2025", "idade 2 anos", "mãe 120 pai 33",
 * "observação mancando da pata direita", "limpar observação", "salvar", "parar de ouvir".
 */
fun interpretarComandoVoz(fala: String, opcoes: OpcoesVoz = OpcoesVoz()): List<ComandoVoz> {
    val t = tokens(fala)
    // as palavras como foram ditas (com acento), para nome e observação
    val originais = HashMap<String, String>()
    for (o in fala.trim().split(Regex("\\s+"))) {
        val limpo = o.trim('.', ',', '!', '?')
        if (limpo.isNotEmpty()) originais.putIfAbsent(semAcento(limpo.lowercase()), limpo)
    }
    val original: (List<String>) -> String = { ts -> ts.joinToString(" ") { originais[it] ?: it } }

    // corta a fala nos gatilhos
    class Trecho(val campo: CampoVoz?, val valor: MutableList<String> = mutableListOf(), var fechado: Boolean = false)
    val trechos = mutableListOf<Trecho>()
    var i = 0
    while (i < t.size) {
        val g = gatilhoEm(t, i)
        if (g != null) {
            val (campo, tamanho) = g
            i += tamanho
            // Nome da fazenda logo depois do campo leva junto as palavras dele, mesmo as que
            // seriam gatilho: "protocolo entrada padrão" não é "data de entrada".
            val lista = when (campo) {
                CampoVoz.ESTAGIO -> opcoes.estagios
                CampoVoz.PASTO -> opcoes.pastos
                CampoVoz.FORNECEDOR -> opcoes.fornecedores
                CampoVoz.PROTOCOLO -> opcoes.protocolos
                else -> emptyList()
            }
            val doNome = opcaoNoInicio(t, i, lista, campo.rotulo)
            when {
                doNome > 0 -> {
                    trechos += Trecho(campo, t.subList(i, i + doNome).toMutableList(), fechado = true)
                    i += doNome
                }
                campo == CampoVoz.OBSERVACAO -> {
                    // observação é texto livre: vai até o fim (menos um "salvar" no final)
                    var fim = t.size
                    for (s in listOf(CampoVoz.SALVAR, CampoVoz.PARAR)) {
                        val ultimo = (i until t.size).lastOrNull { gatilhoEm(t, it)?.first == s }
                        if (ultimo != null && (gatilhoEm(t, ultimo)?.second ?: 0) + ultimo == t.size) fim = minOf(fim, ultimo)
                    }
                    trechos += Trecho(campo, t.subList(i, fim).toMutableList(), fechado = true)
                    i = fim
                }
                else -> trechos += Trecho(campo)
            }
            continue
        }
        if (trechos.isEmpty() || trechos.last().fechado) trechos += Trecho(null)
        trechos.last().valor += t[i]
        i++
    }

    val categoriasNorm = opcoes.categorias.associateBy { normal(it) }
    val racasNorm = opcoes.racas.associateBy { normal(it) }
    val saida = mutableListOf<ComandoVoz>()
    // Palavras sem campo: categoria ou raça ditas sozinhas ("novilha", "nelore"). Só valem
    // numa fala com algum campo ("fêmea novilha") ou numa fala curtinha ("novilha"):
    // no curral se fala "boi" e "vaca" o tempo todo ("passa o boi aí") e isso não é comando.
    val aceitaSoltas = trechos.any { it.campo != null } || t.size <= 2
    fun soltas(palavras: List<String>) {
        if (!aceitaSoltas) return
        for (p in palavras) {
            val cat = categoriasNorm[p]
            val raca = racasNorm[p]
            if (cat != null) saida += ComandoVoz.Categoria(cat) else if (raca != null) saida += ComandoVoz.Raca(raca)
        }
    }

    // "sim" / "não" sozinhos respondem a pergunta aberta (no meio da conversa não valem)
    if (t.size <= 2 && t.firstOrNull() in setOf("sim", "isso", "certo")) return listOf(ComandoVoz.Confirmar)
    if (t.size <= 2 && t.firstOrNull() == "nao") return listOf(ComandoVoz.Corrigir)

    var k = 0
    while (k < trechos.size) {
        val tr = trechos[k]
        when (val campo = tr.campo) {
            null, CampoVoz.SEXO -> soltas(tr.valor)
            CampoVoz.MACHO -> { saida += ComandoVoz.Sexo(true); soltas(tr.valor) }
            CampoVoz.FEMEA -> { saida += ComandoVoz.Sexo(false); soltas(tr.valor) }
            CampoVoz.SALVAR -> { saida += ComandoVoz.Salvar; soltas(tr.valor) }
            CampoVoz.PARAR -> saida += ComandoVoz.Parar
            CampoVoz.CONFIRMAR -> saida += ComandoVoz.Confirmar
            CampoVoz.CORRIGIR -> saida += ComandoVoz.Corrigir
            CampoVoz.DESFAZER -> saida += ComandoVoz.Desfazer
            CampoVoz.LIMPAR -> {
                val proximo = trechos.getOrNull(k + 1)
                val alvo = proximo?.campo
                if (tr.valor.isEmpty() && proximo != null && alvo != null && alvo.ordinal <= CampoVoz.OBSERVACAO.ordinal) {
                    saida += ComandoVoz.Limpar(alvo)
                    soltas(proximo.valor)
                    k++
                } else {
                    saida += ComandoVoz.Erro("Limpar o quê? Diga, por exemplo: limpar observação.")
                }
            }
            else -> {
                val l = lerCampo(campo, tr.valor, opcoes, original)
                l.comando?.let { saida += it }
                soltas(tr.valor.drop(l.usados))
            }
        }
        k++
    }
    return saida
}

/** Frase curta para o app repetir o que entendeu ("brinco 4 2 2, peso 350 quilos"). */
fun fraseDoComando(c: List<ComandoVoz>): String = c.filter { it !is ComandoVoz.Erro }.joinToString(", ") {
    when (it) {
        is ComandoVoz.Brinco -> "brinco " + it.numero.toCharArray().joinToString(" ")
        is ComandoVoz.Sisbov -> "SISBOV anotado"
        is ComandoVoz.Nome -> "nome ${it.texto}"
        is ComandoVoz.Sexo -> if (it.macho) "macho" else "fêmea"
        is ComandoVoz.Raca -> it.nome
        is ComandoVoz.Categoria -> it.nome
        is ComandoVoz.Estagio -> "estágio ${it.nome}"
        is ComandoVoz.Pasto -> "pasto ${it.nome}"
        is ComandoVoz.Origem -> "origem ${it.valor.rotuloOrigem()}"
        is ComandoVoz.Fornecedor -> "fornecedor ${it.nome}"
        is ComandoVoz.Protocolo -> "protocolo ${it.nome}"
        is ComandoVoz.Peso -> "peso ${it.kg.toString().removeSuffix(".0").replace('.', ',')} quilos"
        is ComandoVoz.Idade -> "${it.meses} meses"
        is ComandoVoz.Nascimento -> "nascimento ${it.data}"
        is ComandoVoz.Entrada -> "entrada ${it.data}"
        is ComandoVoz.Mae -> "mãe " + it.brinco.toCharArray().joinToString(" ")
        is ComandoVoz.Pai -> "pai " + it.brinco.toCharArray().joinToString(" ")
        is ComandoVoz.Observacao -> "observação anotada"
        is ComandoVoz.Limpar -> "${it.campo.rotulo} apagado"
        ComandoVoz.Salvar -> "conferir e salvar"
        ComandoVoz.Parar -> "microfone desligado"
        ComandoVoz.Confirmar -> "confirmado"
        ComandoVoz.Corrigir -> "pode corrigir"
        ComandoVoz.Desfazer -> "desfazer o último"
        is ComandoVoz.Erro -> ""
    }
}
