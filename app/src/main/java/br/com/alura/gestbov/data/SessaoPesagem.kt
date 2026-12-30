package br.com.alura.gestbov.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/** Linha do rascunho de cada fazenda. A 1 era a única, de quando o rascunho era do aparelho. */
const val SESSAO_PESAGEM_ANTIGA = 1

fun idSessaoPesagem(fazendaId: String?): Int =
    fazendaId.orEmpty().hashCode().let { if (it == SESSAO_PESAGEM_ANTIGA || it == 0) 2 else it }

/**
 * Rascunho da sessão de pesagem em andamento.
 * O JSON guarda as pesagens ainda não finalizadas; a linha é substituída a cada alteração.
 */
@Entity(tableName = "sessoes_pesagem")
data class SessaoPesagemEntity(
    /** [idSessaoPesagem] da fazenda. */
    @PrimaryKey val id: Int,
    val pesagensJson: String,
    val lote: String?,
    val atualizadoEm: Long
)

@Dao
interface SessaoPesagemDao {
    @Query("SELECT * FROM sessoes_pesagem WHERE id = :id LIMIT 1")
    suspend fun carregar(id: Int): SessaoPesagemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun salvar(sessao: SessaoPesagemEntity)

    @Query("DELETE FROM sessoes_pesagem WHERE id = :id")
    suspend fun limpar(id: Int)
}
