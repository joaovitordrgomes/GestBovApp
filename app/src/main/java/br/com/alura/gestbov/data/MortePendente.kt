package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import br.com.alura.gestbov.api.codigoDaBase
import br.com.alura.gestbov.api.detalheOriginal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

/**
 * Morte registrada no curral que ainda não subiu. Enquanto a linha existe, o animal some das telas
 * ([AnimalDao.observar]) mas continua no banco: se a base recusar, ou o peão desfizer, ele volta.
 */
@Entity(
    tableName = "mortes_pendentes",
    indices = [Index(value = ["fazendaId"]), Index(value = ["animalId"], unique = true)]
)
data class MortePendente(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fazendaId: String,
    /** id local (Room) do animal. */
    val animalId: Long,
    /** id do animal na base (o backup religa por ele). */
    val remotoId: String,
    val brinco: String,
    /** yyyy-MM-dd */
    val data: String,
    val causa: String?,
    val chave: String,
    val criadoEm: Long = System.currentTimeMillis()
)

@Dao
interface MortePendenteDao {
    @Query("SELECT * FROM mortes_pendentes WHERE fazendaId = :fazendaId ORDER BY criadoEm, id")
    suspend fun listar(fazendaId: String): List<MortePendente>

    @Query("SELECT COUNT(*) FROM mortes_pendentes WHERE fazendaId = :fazendaId")
    fun contar(fazendaId: String): Flow<Int>

    /** -1 = este animal já está na fila. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun inserir(m: MortePendente): Long

    /** Quantas linhas saíram: 0 = já tinha subido (ou sido recusada). */
    @Query("DELETE FROM mortes_pendentes WHERE animalId = :animalId")
    suspend fun excluirDoAnimal(animalId: Long): Int

    /** Logout: o que é desta fazenda sai do aparelho. */
    @Query("DELETE FROM mortes_pendentes WHERE fazendaId = :fazendaId")
    suspend fun apagarDaFazenda(fazendaId: String)
}

/** A base já não tem este animal ativo: a morte já está lá (ou alguém deu baixa pelo site). */
fun HttpException.animalJaSaiu(): Boolean = code() == 404 || (code() == 409 && codigoDaBase() == "animal_inativo")

/**
 * Envio da fila de mortes. Vai por último: a base não aceita pesagem nem aplicação de animal morto,
 * então a morte espera o que ainda falta subir dele ([temPendencia]).
 *  - sem rede, base fora do ar, 401/429: para e deixa na fila;
 *  - animal que já saiu na base: conta como feito (reenvio depois de perder a resposta);
 *  - recusa definitiva: sai da fila, o animal volta para as telas e o motivo vai para o histórico.
 */
class FilaMortes(
    private val dao: MortePendenteDao,
    private val buscarAnimal: suspend (animalId: Long) -> Animal?,
    private val temPendencia: suspend (animalId: Long) -> Boolean,
    private val enviador: suspend (MortePendente) -> Unit,
    private val aoConcluir: suspend (MortePendente) -> Unit,
    private val aoRecusar: suspend (MortePendente, motivo: String) -> Unit
) {
    private val mutex = Mutex()

    suspend fun enviar(fazendaId: String) = mutex.withLock {
        for (m in dao.listar(fazendaId)) {
            val animal = buscarAnimal(m.animalId)
            if (animal == null || animal.fazendaId != fazendaId) {
                dao.excluirDoAnimal(m.animalId)
                continue
            }
            if (temPendencia(m.animalId)) continue
            try {
                enviador(m)
                aoConcluir(m)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                when {
                    e.animalJaSaiu() -> aoConcluir(m)
                    e.recusaDefinitiva() || codigoHttpEhConflito(e.code()) -> {
                        dao.excluirDoAnimal(m.animalId)
                        aoRecusar(m, e.detalheOriginal())
                    }
                    else -> return@withLock
                }
            } catch (_: Exception) {
                return@withLock // sem rede: tudo espera
            }
        }
    }
}

/**
 * Por que esta data de morte não serve (null = serve). A base recusa a que vem antes da última
 * pesagem ou aplicação; conferir aqui evita descobrir só quando a internet voltar.
 * Datas em yyyy-MM-dd, que se comparam como texto.
 */
fun erroNaDataDaMorte(data: String?, hoje: String, ultimoRegistro: String?): String? = when {
    data == null -> "Use o formato dd/mm/aaaa."
    data > hoje -> "A data não pode ser no futuro."
    ultimoRegistro != null && data < ultimoRegistro ->
        "Ele foi pesado ou tratado em ${ultimoRegistro.split('-').reversed().joinToString("/")}. A morte não pode ser antes disso."
    else -> null
}
