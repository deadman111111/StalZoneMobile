package ru.stalzone.server.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import ru.stalzone.server.config.DbConfig
import javax.sql.DataSource

/** Подключение к PostgreSQL: пул соединений и миграции Flyway. */
object DatabaseFactory {

    /**
     * Создаёт пул соединений, применяет миграции из db/migration и подключает Exposed.
     * @param config параметры подключения
     * @return пул соединений (закрывается при остановке сервера)
     */
    fun init(config: DbConfig): HikariDataSource {
        val dataSource = HikariDataSource(
            HikariConfig().apply {
                jdbcUrl = config.url
                username = config.user
                password = config.password
                maximumPoolSize = 8
                isAutoCommit = false
                transactionIsolation = "TRANSACTION_READ_COMMITTED"
            },
        )
        migrate(dataSource)
        Database.connect(dataSource)
        return dataSource
    }

    /** Применяет SQL-миграции, чтобы схема базы совпадала с ER-диаграммой. */
    fun migrate(dataSource: DataSource) {
        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate()
    }
}

/** Выполняет блок в транзакции базы данных, не блокируя поток обработки запросов. */
suspend fun <T> dbQuery(block: suspend () -> T): T =
    newSuspendedTransaction(Dispatchers.IO) { block() }
