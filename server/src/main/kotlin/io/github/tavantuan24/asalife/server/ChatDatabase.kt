package io.github.tavantuan24.asalife.server

import java.io.File
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.Table
import org.jetbrains.exposed.sql.deleteAll
import org.jetbrains.exposed.sql.deleteWhere
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.VarCharColumnType
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.statements.StatementType
import org.jetbrains.exposed.sql.transactions.transaction

data class StoredTurn(
    val id: String,
    val role: String,
    val content: String,
    val createdAtEpochMillis: Long,
)

class ChatDatabase(
    path: String,
) {
    private val database: Database

    init {
        val file = File(path)
        file.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs() && !parent.exists()) {
                error("Could not create database directory " + parent.path)
            }
        }
        database = Database.connect(
            url = "jdbc:sqlite:" + file.absolutePath,
            driver = "org.sqlite.JDBC",
            setupConnection = { connection ->
                connection.createStatement().use { statement ->
                    statement.execute("PRAGMA journal_mode=WAL")
                    statement.execute("PRAGMA busy_timeout=5000")
                }
            },
        )
        transaction(database) {
            SchemaUtils.create(ChatMessages, RateBuckets, ChatReports)
        }
    }

    fun recent(installId: String, limit: Int): List<StoredTurn> = transaction(database) {
        ChatMessages.selectAll()
            .where { ChatMessages.installId eq installId }
            .orderBy(ChatMessages.createdAt to SortOrder.ASC)
            .map { row ->
                StoredTurn(
                    id = row[ChatMessages.id],
                    role = row[ChatMessages.role],
                    content = row[ChatMessages.content],
                    createdAtEpochMillis = row[ChatMessages.createdAt],
                )
            }
            .takeLast(limit)
    }

    /** Chat history now lives on the phone; drops whatever an older server stored. */
    fun purgeMessages(): Int = transaction(database) {
        ChatMessages.deleteAll()
    }

    fun deleteHistory(installId: String): Int = transaction(database) {
        ChatMessages.deleteWhere { ChatMessages.installId eq installId }
    }

    fun insertReport(installId: String, content: String, reason: String?, createdAt: Long) {
        transaction(database) {
            ChatReports.insert {
                it[ChatReports.installId] = installId
                it[ChatReports.content] = content
                it[ChatReports.reason] = reason
                it[ChatReports.createdAt] = createdAt
            }
        }
    }

    fun reportCount(): Long = transaction(database) { ChatReports.selectAll().count() }

    fun incrementBucket(bucket: String, day: String): Int = transaction(database) {
        val next = exec(
            """
            INSERT INTO rate_buckets (bucket, day, count)
            VALUES (?, ?, 1)
            ON CONFLICT(bucket, day) DO UPDATE SET count = count + 1
            RETURNING count
            """.trimIndent(),
            args = listOf(
                VarCharColumnType(160) to bucket,
                VarCharColumnType(16) to day,
            ),
            explicitStatementType = StatementType.SELECT,
        ) { rs ->
            if (!rs.next()) error("rate bucket increment returned no row")
            rs.getInt(1)
        }
        next ?: error("rate bucket increment returned no row")
    }
}

object ChatMessages : Table("chat_messages") {
    val id = varchar("id", 64)
    val installId = varchar("install_id", 64).index()
    val role = varchar("role", 16)
    val content = text("content")
    val createdAt = long("created_at")

    override val primaryKey = PrimaryKey(id)
}

/** AI replies a user reported from the app. Read on the server with sqlite3 (see server/README.md). */
object ChatReports : Table("chat_reports") {
    val id = long("id").autoIncrement()
    val installId = varchar("install_id", 64)
    val content = text("content")
    val reason = varchar("reason", REPORT_REASON_MAX).nullable()
    val createdAt = long("created_at")

    override val primaryKey = PrimaryKey(id)
}

object RateBuckets : Table("rate_buckets") {
    val bucket = varchar("bucket", 160)
    val day = varchar("day", 16)
    val count = integer("count")

    override val primaryKey = PrimaryKey(bucket, day)
}
