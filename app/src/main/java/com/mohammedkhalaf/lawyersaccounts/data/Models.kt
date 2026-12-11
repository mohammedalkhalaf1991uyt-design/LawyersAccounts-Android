package com.mohammedkhalaf.lawyersaccounts.data

import androidx.room.*

@Entity(tableName = "lawyers")
data class Lawyer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val notes: String = ""
)

@Entity(
    tableName = "cases",
    foreignKeys = [ForeignKey(entity = Lawyer::class, parentColumns = ["id"], childColumns = ["lawyerId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("lawyerId")]
)
data class LegalCase(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val lawyerId: Long,
    val claimant: String,
    val caseType: String,
    val caseNumber: String,
    val fee: Long = 300000,
    val advance: Long = 0,
    val completed: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null,
    val notes: String = ""
) {
    val remaining: Long get() = (fee - advance).coerceAtLeast(0)
}

@Dao
interface LawyersDao {
    @Query("SELECT * FROM lawyers ORDER BY name") fun observeLawyers(): kotlinx.coroutines.flow.Flow<List<Lawyer>>
    @Insert suspend fun insertLawyer(lawyer: Lawyer): Long
    @Update suspend fun updateLawyer(lawyer: Lawyer)
    @Delete suspend fun deleteLawyer(lawyer: Lawyer)

    @Query("SELECT * FROM cases ORDER BY createdAt DESC") fun observeCases(): kotlinx.coroutines.flow.Flow<List<LegalCase>>
    @Query("SELECT * FROM cases WHERE lawyerId = :lawyerId ORDER BY createdAt DESC") fun observeCasesForLawyer(lawyerId: Long): kotlinx.coroutines.flow.Flow<List<LegalCase>>
    @Insert suspend fun insertCase(item: LegalCase)
    @Update suspend fun updateCase(item: LegalCase)
    @Delete suspend fun deleteCase(item: LegalCase)
}

@Database(entities = [Lawyer::class, LegalCase::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): LawyersDao
}
